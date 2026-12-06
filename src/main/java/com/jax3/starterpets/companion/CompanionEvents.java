package com.jax3.starterpets.companion;

import com.jax3.starterpets.config.ModConfigs;
import com.jax3.starterpets.network.CompanionListPayload;
import com.jax3.starterpets.network.Net;
import com.jax3.starterpets.network.OpenStarterPayload;
import com.jax3.starterpets.species.CompanionSpecies;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The game events that make companions work. */
public final class CompanionEvents {
    /** Ticks between friendship from petting. */
    public static final int PET_COOLDOWN = 60 * 20;
    /** Ticks between friendship and experience from feeding (it still heals). */
    public static final int FEED_COOLDOWN = 30 * 20;

    private CompanionEvents() {}

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel level && Companions.isCompanion(mob) && mob.isAlive()) {
            CompanionBehaviour.tick(mob, Companions.data(mob), level);
        }
    }

    // ------------------------------------------------------------------ interacting

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (!(target instanceof Mob mob) || !Companions.isCompanion(mob)) return;
        Player player = event.getEntity();
        CompanionData data = Companions.data(mob);
        if (!player.getUUID().equals(data.owner)) {
            // Nobody else can tame, breed, feed or take from someone's companion.
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            event.setCancellationResult(InteractionResult.PASS);
            event.setCanceled(true);
            return;
        }
        ItemStack stack = event.getItemStack();
        Optional<CompanionSpecies> species = Companions.species(data, mob.level().isClientSide());
        boolean food = species.isPresent() && species.get().eats(stack);
        if (!food && !stack.isEmpty() && !data.isDowned(mob.level().getGameTime())) return; // leads, name tags, dyes: vanilla
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (!(player instanceof ServerPlayer owner) || !(mob.level() instanceof ServerLevel level)) return;
        long time = level.getGameTime();
        if (data.isDowned(time)) {
            if (food) {
                consume(owner, stack);
                KnockOut.revive(mob, 0.5f);
            } else {
                owner.sendOverlayMessage(Component.translatable("starterpets.message.knocked_out", Companions.displayName(data)));
            }
            return;
        }
        if (food) {
            feed(owner, mob, data, stack, level);
        } else if (owner.isShiftKeyDown()) {
            CompanionBehaviour.command(mob, data.mode == Mode.SIT ? Mode.FOLLOW : Mode.SIT);
            owner.sendOverlayMessage(Component.translatable("starterpets.message.mode", Companions.displayName(data),
                    Component.translatable(Companions.data(mob).mode.translationKey())));
        } else {
            pet(owner, mob, data, level);
        }
    }

    private static void consume(ServerPlayer owner, ItemStack stack) {
        if (!owner.getAbilities().instabuild) stack.shrink(1);
    }

    static void feed(ServerPlayer owner, Mob mob, CompanionData data, ItemStack stack, ServerLevel level) {
        boolean favourite = data.favourite != null && stack.is(data.favourite);
        long time = level.getGameTime();
        boolean counts = data.timers.feedReadyAt() <= time;
        if (!counts && mob.getHealth() >= mob.getMaxHealth()) {
            owner.sendOverlayMessage(Component.translatable("starterpets.message.not_hungry", Companions.displayName(data)));
            return;
        }
        consume(owner, stack);
        mob.heal(favourite ? 8 : 4);
        level.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.7f, 1.2f);
        level.sendParticles(favourite ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(),
                favourite ? 5 : 3, 0.3, 0.2, 0.3, 0.0);
        if (counts) {
            CompanionData updated = Companions.data(mob).copy();
            updated.timers = updated.timers.withFeedReadyAt(time + FEED_COOLDOWN);
            Companions.update(mob, updated);
            Progression.addFriendship(mob, favourite ? 5 : 2, data.personality.feeding);
            Progression.addXp(mob, Progression.FEED_XP);
            if (favourite) owner.sendOverlayMessage(Component.translatable("starterpets.message.favourite", Companions.displayName(data)));
        }
    }

    static void pet(ServerPlayer owner, Mob mob, CompanionData data, ServerLevel level) {
        long time = level.getGameTime();
        level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 2, 0.25, 0.1, 0.25, 0.0);
        mob.playAmbientSound();
        if (data.timers.petReadyAt() > time) return;
        CompanionData updated = data.copy();
        updated.timers = updated.timers.withPetReadyAt(time + PET_COOLDOWN);
        Companions.update(mob, updated);
        Progression.addFriendship(mob, 1, data.personality.petting);
    }

    // ------------------------------------------------------------------ damage and knock-outs

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Mob mob) || !Companions.isCompanion(mob)) return;
        CompanionData data = Companions.data(mob);
        DamageSource source = event.getSource();
        if (source.is(DamageTypes.GENERIC_KILL)) return;
        if (data.isDowned(mob.level().getGameTime()) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            return;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && (attacker.getUUID().equals(data.owner)
                || Companions.isCompanion(attacker) && data.owner != null && data.owner.equals(Companions.data(attacker).owner))) {
            event.setCanceled(true); // its owner and its owner's other companions can't hurt it
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        DamageSource source = event.getSource();
        if (entity instanceof Mob mob && Companions.isCompanion(mob)) {
            companionDied(event, mob, source, level);
            return;
        }
        // Experience for the companion that made the kill, and a little for companions fighting beside their owner.
        Entity killer = source.getEntity();
        if (killer instanceof Mob companion && Companions.isCompanion(companion)) {
            Progression.addXp(companion, Progression.killXp(entity));
            CompanionData data = Companions.data(companion);
            ServerPlayer owner = Companions.owner(level.getServer(), data);
            if (owner != null && entity instanceof Mob victim && victim.getTarget() == owner) {
                Progression.addFriendship(companion, 1, data.personality.protecting);
            }
        } else if (killer instanceof ServerPlayer player) {
            for (Mob companion : Companions.nearby(player, 16)) {
                if (!Companions.data(companion).isDowned(level.getGameTime())) Progression.addXp(companion, Progression.ASSIST_XP);
            }
        }
    }

    private static void companionDied(LivingDeathEvent event, Mob mob, DamageSource source, ServerLevel level) {
        CompanionData data = Companions.data(mob);
        ServerPlayer owner = Companions.owner(level.getServer(), data);
        if (source.is(DamageTypes.GENERIC_KILL) || ModConfigs.get(ModConfigs.SERVER.permanentDeath)) {
            // /kill, or permanent death: it's gone.
            if (owner != null) {
                PlayerCompanions records = Companions.records(owner);
                records.remove(mob.getUUID());
                Companions.saveRecords(owner, records);
                owner.sendSystemMessage(Component.translatable("starterpets.message.died", Companions.displayName(data)));
            }
            return;
        }
        event.setCanceled(true);
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            // Fell into the void: back to its owner (or the world's spawn) before it's knocked out.
            if (owner != null) Companions.teleportTo(mob, owner);
            else mob.teleportTo(level.getRespawnData().pos().getX() + 0.5, level.getRespawnData().pos().getY(), level.getRespawnData().pos().getZ() + 0.5);
        }
        KnockOut.knockOut(mob, (ServerLevel) mob.level());
    }

    // ------------------------------------------------------------------ loading, logging in and out

    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel level) || !Companions.isCompanion(mob)) return;
        CompanionData data = Companions.data(mob);
        ServerPlayer owner = Companions.owner(level.getServer(), data);
        if (owner != null) {
            PlayerCompanions.Entry entry = Companions.records(owner).get(mob.getUUID());
            if (entry == null) {
                CompanionBehaviour.release(mob); // released or reset while it was unloaded
                return;
            }
            if (Companions.isOutdated(mob, entry)) {
                event.setCanceled(true); // an older copy: the companion has been summoned again since
                return;
            }
        }
        CompanionBehaviour.prepare(mob);
        CompanionBehaviour.applyLevel(mob, data, false);
    }

    @SubscribeEvent
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getLevel() instanceof ServerLevel level) || !Companions.isCompanion(mob)) return;
        if (mob.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK) return;
        // Unloaded with its chunk: keep a fresh copy in its owner's records to summon it from.
        ServerPlayer owner = Companions.owner(level.getServer(), Companions.data(mob));
        if (owner == null) return;
        PlayerCompanions records = Companions.records(owner);
        PlayerCompanions.Entry entry = records.get(mob.getUUID());
        if (entry != null && entry.place == PlayerCompanions.Place.OUT) {
            Companions.snapshot(mob, entry);
            Companions.saveRecords(owner, records);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PlayerCompanions records = Companions.records(player);
        for (PlayerCompanions.Entry entry : records.entries()) {
            if (entry.place != PlayerCompanions.Place.OUT) continue;
            Mob mob = Companions.find(player.level().getServer(), entry.uuid);
            if (mob == null) continue;
            Companions.snapshot(mob, entry);
            if (entry.data.mode == Mode.FOLLOW && !entry.data.isDowned(mob.level().getGameTime())) {
                // Followers go with their owner and come back when they do.
                entry.place = PlayerCompanions.Place.WITH_OWNER;
                mob.discard();
            }
        }
        Companions.saveRecords(player, records);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PlayerCompanions records = Companions.records(player);
        for (PlayerCompanions.Entry entry : List.copyOf(records.entries())) {
            if (entry.place == PlayerCompanions.Place.WITH_OWNER) Companions.respawn(player, entry, Mode.FOLLOW);
        }
        if (!records.claimed && ModConfigs.get(ModConfigs.SERVER.offerStarterOnJoin)) {
            Net.send(player, new OpenStarterPayload());
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) bringFollowers(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) bringFollowers(player);
    }

    /** Brings following companions from other dimensions (or far away) to the player. */
    private static void bringFollowers(ServerPlayer player) {
        for (PlayerCompanions.Entry entry : List.copyOf(Companions.records(player).entries())) {
            if (entry.place != PlayerCompanions.Place.OUT || entry.data.mode != Mode.FOLLOW) continue;
            Mob mob = Companions.find(player.level().getServer(), entry.uuid);
            if (mob != null && !Companions.data(mob).isDowned(mob.level().getGameTime())
                    && (mob.level() != player.level() || mob.distanceTo(player) > ModConfigs.get(ModConfigs.SERVER.teleportDistance))) {
                Companions.teleportTo(mob, player);
            }
        }
        CompanionListPayload.sendTo(player);
    }

    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.wakeImmediately() || !(event.getEntity() instanceof ServerPlayer player)) return;
        // Slept through the night with companions nearby.
        for (Mob companion : Companions.nearby(player, 16)) {
            Progression.addFriendship(companion, 3, Companions.data(companion).personality.sleeping);
        }
    }

    // The mob a companion is attacking should be fought back by its other companions too, but not chased forever:
    // CompanionBehaviour drops a target more than 32 blocks away.
}

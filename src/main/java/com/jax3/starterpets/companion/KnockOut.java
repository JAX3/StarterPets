package com.jax3.starterpets.companion;

import com.jax3.starterpets.config.ModConfigs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;

/**
 * Companions are knocked out instead of dying: they lie still and can't be hurt until they get up on their own or
 * their owner feeds them.
 */
public final class KnockOut {
    private KnockOut() {}

    public static void knockOut(Mob mob, ServerLevel level) {
        CompanionData data = Companions.data(mob).copy();
        long until = level.getGameTime() + ModConfigs.get(ModConfigs.SERVER.knockedOutSeconds) * 20L;
        data.timers = data.timers.withDownedUntil(until);
        mob.setHealth(1);
        mob.clearFire();
        mob.removeAllEffects();
        com.jax3.starterpets.compat.Mc.setInvulnerable(mob, true);
        mob.setNoAi(true);
        mob.getNavigation().stop();
        mob.setTarget(null);
        CompanionBehaviour.state(mob).target = null;
        if (mob instanceof TamableAnimal tamable) tamable.setInSittingPose(true);
        Companions.update(mob, data);
        level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.NEUTRAL, 0.8f, 0.6f);
        level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.4, mob.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
        ServerPlayer owner = Companions.owner(level.getServer(), data);
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable("starterpets.message.knocked_out_long", Companions.displayName(data),
                    ModConfigs.get(ModConfigs.SERVER.knockedOutSeconds)));
        }
    }

    static void tickDowned(Mob mob, CompanionData data, ServerLevel level) {
        mob.setDeltaMovement(mob.getDeltaMovement().multiply(0, 1, 0));
        if (level.getGameTime() % 20 == mob.getId() % 20) {
            level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 2, 0.15, 0.05, 0.15, 0.0);
        }
    }

    /** Gets it up with {@code healthFraction} of its health. */
    public static void revive(Mob mob, float healthFraction) {
        CompanionData data = Companions.data(mob).copy();
        data.timers = data.timers.withDownedUntil(0);
        com.jax3.starterpets.compat.Mc.setInvulnerable(mob, false);
        mob.setNoAi(false);
        mob.setHealth(Math.max(1, mob.getMaxHealth() * healthFraction));
        if (mob instanceof TamableAnimal tamable) tamable.setInSittingPose(data.mode == Mode.SIT);
        Companions.update(mob, data);
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
            level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.4f, 1.8f);
            ServerPlayer owner = Companions.owner(level.getServer(), data);
            if (owner != null) owner.sendOverlayMessage(Component.translatable("starterpets.message.revived", Companions.displayName(data)));
        }
    }
}

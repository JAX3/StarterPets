package com.jax3.starterpets.companion;

import com.jax3.starterpets.config.ModConfigs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Experience, levels and friendship. */
public final class Progression {
    public static final int ABILITY_XP = 3;
    public static final int BIOME_XP = 20;
    public static final int TRAVEL_XP = 2;
    public static final int TRAVEL_BLOCKS = 100;
    public static final int FEED_XP = 5;
    public static final int ASSIST_XP = 3;
    public static final int MAX_FRIENDSHIP = 100;

    private Progression() {}

    /** Experience for a kill: more for tougher mobs. */
    public static int killXp(LivingEntity victim) {
        return 10 + Mth.clamp((int) (victim.getMaxHealth() / 2), 0, 40);
    }

    /** Adds experience (times the config multiplier), levelling up as many times as it covers. */
    public static void addXp(Mob mob, int amount) {
        CompanionData data = Companions.data(mob).copy();
        int levels = addXp(data, (int) Math.round(amount * ModConfigs.get(ModConfigs.SERVER.xpMultiplier)), Companions.maxLevel());
        Companions.update(mob, data);
        if (levels > 0) onLevelUp(mob, data);
    }

    /** Adds experience to {@code data}; returns how many levels it gained. Pure: no world needed (unit-tested). */
    public static int addXp(CompanionData data, int amount, int maxLevel) {
        if (data.level >= maxLevel || amount <= 0) return 0;
        data.xp += amount;
        int gained = 0;
        while (data.level < maxLevel && data.xp >= Companions.xpForNextLevel(data.level)) {
            data.xp -= Companions.xpForNextLevel(data.level);
            data.level++;
            gained++;
        }
        if (data.level >= maxLevel) data.xp = 0;
        return gained;
    }

    private static void onLevelUp(Mob mob, CompanionData data) {
        CompanionBehaviour.applyLevel(mob, data, true);
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 30, 0.4, 0.5, 0.4, 0.3);
            level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.7f, 1.2f);
            ServerPlayer owner = Companions.owner(level.getServer(), data);
            if (owner != null) owner.sendSystemMessage(Component.translatable("starterpets.message.level_up", Companions.displayName(data), data.level));
        }
    }

    /** Adds friendship (times the config multiplier and {@code personalityFactor}), 0 to 100. */
    public static void addFriendship(Mob mob, double amount, double personalityFactor) {
        CompanionData data = Companions.data(mob).copy();
        int before = data.friendship;
        data.friendship = Mth.clamp(data.friendship + (int) Math.round(amount * personalityFactor * ModConfigs.get(ModConfigs.SERVER.friendshipMultiplier)),
                0, MAX_FRIENDSHIP);
        if (data.friendship == before) return;
        Companions.update(mob, data);
        if (data.friendship == MAX_FRIENDSHIP && before < MAX_FRIENDSHIP && mob.level() instanceof ServerLevel level) {
            ServerPlayer owner = Companions.owner(level.getServer(), data);
            if (owner != null) owner.sendSystemMessage(Component.translatable("starterpets.message.best_friends", Companions.displayName(data)));
        }
    }

    /** New biomes and distance travelled with its owner. */
    static void tickExploring(Mob mob, CompanionData data, ServerPlayer owner, ServerLevel level, CompanionBehaviour.State state) {
        Vec3 pos = mob.position();
        if (data.mode == Mode.FOLLOW && state.lastPos != null && mob.distanceTo(owner) < 16) {
            double step = pos.distanceTo(state.lastPos);
            if (step < 4) state.travelled += step; // a teleport isn't travelling
            if (state.travelled >= TRAVEL_BLOCKS) {
                state.travelled -= TRAVEL_BLOCKS;
                addXp(mob, TRAVEL_XP);
            }
        }
        state.lastPos = pos;
        if (level.getGameTime() % 40 != mob.getId() % 40 || data.mode != Mode.FOLLOW) return;
        var key = level.getBiome(mob.blockPosition()).unwrapKey();
        if (key.isEmpty()) return;
        Identifier biome = key.get().identifier();
        if (data.biomes.contains(biome) || data.biomes.size() >= CompanionData.MAX_BIOMES) return;
        CompanionData updated = Companions.data(mob).copy();
        updated.biomes.add(biome);
        Companions.update(mob, updated);
        addXp(mob, BIOME_XP);
        addFriendship(mob, 1, updated.personality.exploring);
        owner.sendOverlayMessage(Component.translatable("starterpets.message.new_biome", Companions.displayName(updated),
                Component.translatable(biome.toLanguageKey("biome"))));
    }
}

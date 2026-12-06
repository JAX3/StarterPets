package com.jax3.starterpets.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.config.ModConfig;

/**
 * The few game calls that differ between the Minecraft versions the mod builds for, for Minecraft 26.3. Every supported
 * version has this class, with the same members, in {@code src/mc/<version>/java}; the shared code only calls these.
 */
public final class Mc {
    private Mc() {}

    /** The Minecraft version this build is for. */
    public static final String VERSION = "26.3";

    /** The config type saved once per world and synced to every client. */
    public static final ModConfig.Type SYNCED_CONFIG = ModConfig.Type.SYNCED;

    /** Grows the block at {@code pos} one bone meal's worth; false when it can't grow. */
    public static boolean bonemeal(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof BonemealableBlock block && block.isValidBonemealTarget(level, pos, state, net.minecraft.world.level.block.BonemealSource.MOB)) {
            block.performBonemeal(level, level.getRandom(), pos, state, net.minecraft.world.level.block.BonemealSource.MOB);
            return true;
        }
        return false;
    }

    /** Makes the entity immune to all damage except /kill and the void (or not). */
    public static void setInvulnerable(net.minecraft.world.entity.Entity entity, boolean invulnerable) {
        entity.setPermanentlyInvulnerable(invulnerable);
    }

    /** Swings the mob's main arm (or head, or paw) for everyone watching. */
    public static void swing(net.minecraft.world.entity.LivingEntity mob) {
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
    }
}

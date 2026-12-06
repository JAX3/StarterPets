package com.jax3.starterpets.compat;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** GameTest calls that differ between Minecraft versions (Minecraft 26.3). Dev only: left out of the released jar. */
public final class McTest {
    private McTest() {}

    /** A server player in {@code gameType} that isn't connected to anything. */
    public static ServerPlayer mockServerPlayer(GameTestHelper h, GameType gameType) {
        return (ServerPlayer) h.makeMockServerPlayer(gameType);
    }

    /** A superflat world for the screen check. */
    public static net.minecraft.world.level.levelgen.WorldDimensions testWorldDimensions(net.minecraft.core.HolderLookup.Provider registries) {
        return net.minecraft.world.level.levelgen.presets.WorldPresets.createTestWorldDimensions(registries);
    }
}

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

    /**
     * A required test's data, open to the sky when {@code skyAccess} (else it's roofed with barriers, as by default),
     * with {@code padding} blocks of empty space kept round it.
     */
    public static <E> net.minecraft.gametest.framework.TestData<E> testData(E env, net.minecraft.resources.Identifier structure,
                                                                            int maxTicks, boolean skyAccess, int padding) {
        return new net.minecraft.gametest.framework.TestData<>(env, net.minecraft.world.level.Level.OVERWORLD, structure, maxTicks, 0, true, net.minecraft.world.level.block.Rotation.NONE, false, 1, 1, skyAccess, padding);
    }
}

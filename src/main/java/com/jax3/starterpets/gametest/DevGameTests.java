package com.jax3.starterpets.gametest;

import net.neoforged.bus.api.IEventBus;

/** Registers the GameTests. Only called outside production; released jars leave the test code out (see build.gradle). */
public final class DevGameTests {
    private DevGameTests() {}

    public static void register(IEventBus modBus) {
        CompanionGameTests.FUNCTIONS.register(modBus);
        modBus.addListener(CompanionGameTests::registerTests);
    }
}

package com.jax3.starterpets.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The mod's settings, in {@code config/starterpets-synced.toml} (on 26.3 a copy in {@code <world>/syncedconfig/}
 * overrides it per world). NeoForge sends it to every client, so their screens show the same numbers as the server.
 */
public final class ModConfigs {
    public static final Server SERVER;
    public static final ModConfigSpec SERVER_SPEC;

    static {
        var server = new ModConfigSpec.Builder().configure(Server::new);
        SERVER = server.getLeft();
        SERVER_SPEC = server.getRight();
    }

    private ModConfigs() {}

    /** Reads a value, or its default before the config is loaded (on the main menu, in unit tests). */
    public static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    public static final class Server {
        public final ModConfigSpec.BooleanValue offerStarterOnJoin;
        public final ModConfigSpec.IntValue maxLevel;
        public final ModConfigSpec.DoubleValue xpMultiplier;
        public final ModConfigSpec.DoubleValue friendshipMultiplier;
        public final ModConfigSpec.DoubleValue cooldownMultiplier;
        public final ModConfigSpec.IntValue knockedOutSeconds;
        public final ModConfigSpec.BooleanValue permanentDeath;
        public final ModConfigSpec.IntValue teleportDistance;

        Server(ModConfigSpec.Builder b) {
            b.push("starter");
            offerStarterOnJoin = b.comment("Open the starter screen when a player who hasn't picked a starter joins. Off: they open it with the companion key (K).")
                    .translation("starterpets.config.offerStarterOnJoin").define("offerStarterOnJoin", true);
            b.pop().push("progression");
            maxLevel = b.comment("Highest level a companion can reach.")
                    .translation("starterpets.config.maxLevel").defineInRange("maxLevel", 50, 1, 100);
            xpMultiplier = b.comment("Multiplies all companion experience.")
                    .translation("starterpets.config.xpMultiplier").defineInRange("xpMultiplier", 1.0, 0.0, 10.0);
            friendshipMultiplier = b.comment("Multiplies all friendship gains.")
                    .translation("starterpets.config.friendshipMultiplier").defineInRange("friendshipMultiplier", 1.0, 0.0, 10.0);
            cooldownMultiplier = b.comment("Multiplies active ability cooldowns (0.5 halves them).")
                    .translation("starterpets.config.cooldownMultiplier").defineInRange("cooldownMultiplier", 1.0, 0.1, 10.0);
            b.pop().push("safety");
            knockedOutSeconds = b.comment("How long a companion stays knocked out before it gets up on its own. Its owner can revive it sooner with food.")
                    .translation("starterpets.config.knockedOutSeconds").defineInRange("knockedOutSeconds", 60, 5, 3600);
            permanentDeath = b.comment("Companions die for good instead of being knocked out.")
                    .translation("starterpets.config.permanentDeath").define("permanentDeath", false);
            teleportDistance = b.comment("A following companion further than this from its owner teleports to them.")
                    .translation("starterpets.config.teleportDistance").defineInRange("teleportDistance", 24, 8, 128);
            b.pop();
        }
    }
}

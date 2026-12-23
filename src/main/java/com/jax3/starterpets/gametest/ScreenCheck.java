package com.jax3.starterpets.gametest;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.client.screen.CompanionScreen;
import com.jax3.starterpets.client.screen.StarterScreen;
import com.jax3.starterpets.companion.CompanionBehaviour;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.KnockOut;
import com.jax3.starterpets.compat.McClient;
import com.jax3.starterpets.compat.McTest;
import com.jax3.starterpets.network.ClaimStarterPayload;
import com.jax3.starterpets.network.RequestCompanionsPayload;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Dev-only client check ({@code ./gradlew runClient -PscreenCheck}): makes a flat world, screenshots the starter screen
 * that opens on joining, a few starters, claiming one, and the companion screen awake and knocked out, then quits.
 * Screenshots land in {@code run/screenshots}. Left out of released jars with the GameTests.
 */
public final class ScreenCheck {
    private static boolean worldRequested;
    private static int tick;

    private ScreenCheck() {}

    public static void register() {
        StarterPets.LOGGER.warn("Starter Pets screen check enabled");
        NeoForge.EVENT_BUS.addListener(ScreenCheck::onScreenOpened);
        NeoForge.EVENT_BUS.addListener(ScreenCheck::onTick);
    }

    private static void onScreenOpened(ScreenEvent.Opening event) {
        if (worldRequested || !(event.getNewScreen() instanceof net.minecraft.client.gui.screens.TitleScreen
                || event.getNewScreen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen)) return;
        worldRequested = true;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                LevelSettings settings = new LevelSettings("SP Check", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                String folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), "SP Check", "");
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(42L, false, false),
                        McTest::testWorldDimensions, new net.minecraft.client.gui.screens.TitleScreen());
            } catch (IOException e) {
                StarterPets.LOGGER.error("Screen check could not create a world", e);
            }
        });
    }

    /** The starters in list order. */
    private static final String[] STARTERS = {"wolf", "cat", "fox", "rabbit", "axolotl", "parrot", "bee", "turtle", "frog", "allay"};

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "sp_" + name + ".png", McClient.mainTarget(mc), 1,
                msg -> StarterPets.LOGGER.warn("Screen check {}: {}", name, msg.getString()));
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null || mc.level == null) return;
        tick++;
        McClient.clearToasts(mc);
        // Every starter in turn: select at 70 + 25i, screenshot 20 ticks later. The ones that come in more than one
        // colour are shown in their third (wrapping round), to check the colour picker.
        if (tick >= 70 && tick < 70 + STARTERS.length * 25) {
            int i = (tick - 70) / 25, step = (tick - 70) % 25;
            if (step == 0) select(mc, i);
            if (step == 5 && McClient.screen(mc) instanceof StarterScreen screen) screen.selectColour(2);
            if (step == 20) shot(mc, "starter_" + STARTERS[i]);
            return;
        }
        switch (tick) {
            case 60 -> {
                StarterPets.LOGGER.info("Screen check: open on join = {}", McClient.screen(mc) instanceof StarterScreen);
                if (!(McClient.screen(mc) instanceof StarterScreen)) McClient.setScreen(mc, new StarterScreen());
            }
            case 335 -> {
                ClientPacketDistributor.sendToServer(new ClaimStarterPayload(StarterPets.id("wolf"), "Rex", "minecraft:black"));
                McClient.setScreen(mc, null);
            }
            // A violet bee beside it (past the one-starter rule), to see a tint drawn in the world.
            case 345 -> server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                SpeciesRegistry.server().get(StarterPets.id("bee")).ifPresent(bee -> {
                    Mob mob = Companions.create(player, StarterPets.id("bee"), bee, "Buzz", "violet");
                    if (mob != null) {
                        var look = player.getLookAngle().multiply(1, 0, 1).normalize();
                        mob.snapTo(player.getX() + look.x * 3 - look.z, player.getY() + 1.4, player.getZ() + look.z * 3 + look.x,
                                player.getYRot() + 180, 0);
                        CompanionBehaviour.command(mob, com.jax3.starterpets.companion.Mode.STAY);
                    }
                });
            });
            case 400 -> shot(mc, "claimed");
            case 405 -> ClientPacketDistributor.sendToServer(new RequestCompanionsPayload(true));
            case 450 -> {
                StarterPets.LOGGER.info("Screen check: companion screen open = {}", McClient.screen(mc) instanceof CompanionScreen);
                shot(mc, "companions");
            }
            case 455 -> server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                for (Mob mob : Companions.nearby(player, 32)) {
                    KnockOut.knockOut(mob, (ServerLevel) mob.level());
                }
            });
            case 500 -> shot(mc, "companions_knocked_out");
            case 510 -> mc.stop();
            default -> { }
        }
    }

    private static void select(Minecraft mc, int index) {
        if (McClient.screen(mc) instanceof StarterScreen screen) screen.select(index);
    }
}

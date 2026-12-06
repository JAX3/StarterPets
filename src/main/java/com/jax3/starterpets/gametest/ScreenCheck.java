package com.jax3.starterpets.gametest;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.client.screen.CompanionScreen;
import com.jax3.starterpets.client.screen.StarterScreen;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.KnockOut;
import com.jax3.starterpets.compat.McClient;
import com.jax3.starterpets.compat.McTest;
import com.jax3.starterpets.network.ClaimStarterPayload;
import com.jax3.starterpets.network.RequestCompanionsPayload;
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
        switch (tick) {
            case 60 -> {
                StarterPets.LOGGER.info("Screen check: open on join = {}", McClient.screen(mc) instanceof StarterScreen);
                if (!(McClient.screen(mc) instanceof StarterScreen)) McClient.setScreen(mc, new StarterScreen());
            }
            case 90 -> shot(mc, "starter_wolf");
            case 95 -> select(mc, 2);
            case 120 -> shot(mc, "starter_fox");
            case 125 -> select(mc, 4);
            case 150 -> shot(mc, "starter_axolotl");
            case 155 -> select(mc, 9);
            case 180 -> shot(mc, "starter_allay");
            case 185 -> {
                ClientPacketDistributor.sendToServer(new ClaimStarterPayload(StarterPets.id("wolf"), "Rex"));
                McClient.setScreen(mc, null);
            }
            case 250 -> shot(mc, "claimed");
            case 255 -> ClientPacketDistributor.sendToServer(new RequestCompanionsPayload(true));
            case 300 -> {
                StarterPets.LOGGER.info("Screen check: companion screen open = {}", McClient.screen(mc) instanceof CompanionScreen);
                shot(mc, "companions");
            }
            case 305 -> server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                for (Mob mob : Companions.nearby(player, 32)) {
                    KnockOut.knockOut(mob, (ServerLevel) mob.level());
                }
            });
            case 350 -> shot(mc, "companions_knocked_out");
            case 360 -> mc.stop();
            default -> { }
        }
    }

    private static void select(Minecraft mc, int index) {
        if (McClient.screen(mc) instanceof StarterScreen screen) screen.select(index);
    }
}

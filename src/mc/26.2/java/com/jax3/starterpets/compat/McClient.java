package com.jax3.starterpets.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/** Client calls that differ between the Minecraft versions the mod builds for (Minecraft 26.2). Client only. */
public final class McClient {
    private McClient() {}

    /** The screen that's open, or null. */
    public static @Nullable Screen screen(Minecraft mc) {
        return mc.gui.screen();
    }

    /** Opens {@code screen}, or closes the open one when it's null. */
    public static void setScreen(Minecraft mc, @Nullable Screen screen) {
        mc.gui.setScreen(screen);
    }

    /** The window's render target, for screenshots. */
    public static com.mojang.blaze3d.pipeline.RenderTarget mainTarget(Minecraft mc) {
        return mc.gameRenderer.mainRenderTarget();
    }

    /** Clears the toasts in the corner (advancements, tutorials). */
    public static void clearToasts(Minecraft mc) {
        mc.gui.toastManager().clear();
    }
}

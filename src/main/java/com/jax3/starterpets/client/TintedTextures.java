package com.jax3.starterpets.client;

import com.jax3.starterpets.StarterPets;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Greyscale copies of mob textures, made the first time a tinted companion is drawn, so its tint ({@link CompanionTint})
 * becomes its colour instead of shading the colours it already has. Each copy is stretched so its brightest pixel is
 * white, keeping tints bright on darker mobs such as the Turtle.
 */
public final class TintedTextures {
    private static final Map<Identifier, Identifier> GREY = new HashMap<>();

    private TintedTextures() {}

    /** The greyscale copy of {@code texture}, or {@code texture} itself if it can't be read. */
    public static Identifier grey(Identifier texture) {
        return GREY.computeIfAbsent(texture, TintedTextures::make);
    }

    private static Identifier make(Identifier texture) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(texture)) {
            NativeImage image = NativeImage.read(in);
            int brightest = 1;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int c = image.getPixel(x, y);
                    if (ARGB.alpha(c) > 0) brightest = Math.max(brightest, luma(c));
                }
            }
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int c = image.getPixel(x, y);
                    int l = Math.min(255, luma(c) * 255 / brightest);
                    image.setPixel(x, y, ARGB.color(ARGB.alpha(c), l, l, l));
                }
            }
            Identifier grey = StarterPets.id("tinted/" + texture.getNamespace() + "/" + texture.getPath());
            mc.getTextureManager().register(grey, new DynamicTexture(grey::toString, image));
            return grey;
        } catch (Exception e) {
            StarterPets.LOGGER.warn("Can't make a tintable copy of {}: {}", texture, e.toString());
            return texture;
        }
    }

    private static int luma(int argb) {
        return (ARGB.red(argb) * 299 + ARGB.green(argb) * 587 + ARGB.blue(argb) * 114) / 1000;
    }
}

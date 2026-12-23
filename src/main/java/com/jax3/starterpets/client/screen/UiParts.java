package com.jax3.starterpets.client.screen;

import com.jax3.starterpets.client.CompanionTint;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesColours;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Drawing helpers shared by the mod's screens. */
final class UiParts {
    static final int PANEL = 0xFF2B2E36;
    static final int INSET = 0xFF17181D;
    static final int BORDER = 0xFF0C0D10;
    static final int TEXT = 0xFFDDE2EE;
    static final int MUTED = 0xFF9AA3C4;
    static final int GOLD = 0xFFFFE58A;
    static final int GOOD = 0xFF7FD67F;
    static final int BAD = 0xFFFF7F7F;

    /** Client-side mobs for previews, one per type, kept until the world changes. */
    private static final Map<EntityType<?>, LivingEntity> PREVIEWS = new HashMap<>();
    /** The colour each preview mob was last given, so it's only set again when it changes. */
    private static final Map<LivingEntity, String> PREVIEW_COLOURS = new HashMap<>();
    private static Object previewLevel;
    /** Ids for preview mobs: negative, so they never match a real entity. */
    private static int nextPreviewId = -1000;

    private UiParts() {}

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, BORDER);
        g.fill(x, y, x + w, y + h, PANEL);
    }

    static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, INSET);
    }

    /** A bar {@code w} wide, filled to {@code fraction}. */
    static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float fraction, int colour) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF34363F);
        int filled = (int) ((w - 2) * Mth.clamp(fraction, 0, 1));
        if (filled > 0) g.fill(x + 1, y + 1, x + 1 + filled, y + h - 1, colour);
    }

    /** Five pips, {@code stars} of them lit. */
    static void stars(GuiGraphicsExtractor g, int x, int y, int stars, int colour) {
        for (int i = 0; i < 5; i++) {
            g.fill(x + i * 9, y, x + i * 9 + 7, y + 6, 0xFF000000);
            g.fill(x + i * 9 + 1, y + 1, x + i * 9 + 6, y + 5, i < stars ? colour : 0xFF3A3D45);
        }
    }

    /** Draws wrapped text; returns the y below it. */
    static int wrapped(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int colour) {
        List<FormattedCharSequence> lines = font.split(text, width);
        for (FormattedCharSequence line : lines) {
            g.text(font, line, x, y, colour, false);
            y += 9;
        }
        return y;
    }

    /** A preview mob of {@code type} (made once per type), or null if it isn't a living mob. */
    static @Nullable LivingEntity preview(EntityType<?> type) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        if (previewLevel != mc.level) {
            PREVIEWS.clear();
            PREVIEW_COLOURS.clear();
            previewLevel = mc.level;
        }
        return PREVIEWS.computeIfAbsent(type, t -> {
            Entity entity = t.create(mc.level, EntitySpawnReason.LOAD);
            if (!(entity instanceof LivingEntity living)) return null;
            living.setId(nextPreviewId--); // never added to the level, but rendering reads the id
            return living;
        });
    }

    /**
     * A preview mob of the species in {@code colour}: one of its colours, or anything else for its first one (the mob's
     * own default when it has none).
     */
    static @Nullable LivingEntity preview(CompanionSpecies species, String colour) {
        LivingEntity entity = preview(species.entity());
        if (entity == null || species.colourValues().isEmpty()) return entity;
        String wanted = SpeciesColours.offers(species, colour) ? colour : species.colourValues().getFirst();
        if (!wanted.equals(PREVIEW_COLOURS.get(entity)) && SpeciesColours.apply(entity, species, wanted)) {
            PREVIEW_COLOURS.put(entity, wanted);
            CompanionTint.setPreview(entity, species.tint(wanted));
        }
        return entity;
    }

    /** Ticks the preview mobs so their idle animations play. */
    static void tickPreviews() {
        for (LivingEntity entity : PREVIEWS.values()) {
            if (entity != null) entity.tickCount++;
        }
    }

    /** Draws a mob in the box, slowly turning. */
    static void entity(GuiGraphicsExtractor g, LivingEntity entity, int x0, int y0, int x1, int y1, float partialTick) {
        float size = Math.max(entity.getBbHeight(), entity.getBbWidth());
        int scale = (int) Math.min(48, (y1 - y0) * 0.55f / Math.max(0.4f, size));
        float time = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + partialTick;
        float turn = Mth.sin(time * 0.03f) * 1.2f;
        InventoryScreen.renderEntityInInventoryFollowsAngle(g, x0, y0, x1, y1, scale, 0.0625f, turn, -0.15f, entity);
    }
}

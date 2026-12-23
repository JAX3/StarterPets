package com.jax3.starterpets.client;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Draws a companion in the tint its owner picked (for the species whose mob comes in one coat): a render-state
 * modifier finds the tint, and {@code LivingEntityRendererMixin} draws the mob from a greyscale copy of its texture
 * ({@link TintedTextures}) with the tint multiplied into the model's colour.
 */
public final class CompanionTint {
    /** The tint for this frame, {@code 0xFFRRGGBB}. Absent: drawn as normal. */
    public static final ContextKey<Integer> TINT = new ContextKey<>(StarterPets.id("tint"));
    /** Tints of the starter screen's preview mobs, which aren't companions. */
    private static final Map<Entity, Integer> PREVIEWS = new WeakHashMap<>();

    private CompanionTint() {}

    /** Shows the preview mob {@code entity} in {@code tint} (-1: as normal). */
    public static void setPreview(Entity entity, int tint) {
        if (tint == -1) PREVIEWS.remove(entity);
        else PREVIEWS.put(entity, tint);
    }

    /** The tint {@code entity} is drawn in, or -1 (also for white, which means its own look). */
    public static int of(Entity entity) {
        Integer preview = PREVIEWS.get(entity);
        int tint;
        if (preview != null) {
            tint = preview;
        } else {
            if (!Companions.isCompanion(entity)) return -1;
            CompanionData data = Companions.data(entity);
            if (data.colour.isEmpty()) return -1;
            tint = SpeciesRegistry.client().get(data.species).map(s -> s.tint(data.colour)).orElse(-1);
        }
        return tint == 0xFFFFFFFF ? -1 : tint;
    }

    /** {@code base} with the tint for {@code state} multiplied in (used by the mixin). */
    public static int apply(LivingEntityRenderState state, int base) {
        Integer tint = state.getRenderData(TINT);
        return tint == null ? base : ARGB.multiply(base, tint);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void register(RegisterRenderStateModifiersEvent event) {
        event.<LivingEntity, LivingEntityRenderState>registerEntityModifier((Class) LivingEntityRenderer.class, (entity, state) -> {
            int tint = of(entity);
            if (tint != -1) state.setRenderData(TINT, tint);
        });
    }
}

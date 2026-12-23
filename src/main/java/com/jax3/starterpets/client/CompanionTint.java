package com.jax3.starterpets.client;

import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesRegistry;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Draws a companion in the tint its owner picked (for the species whose mob comes in one coat): a render-state
 * modifier finds the tint, and {@code LivingEntityRendererMixin} draws the mob from a greyscale copy of its texture
 * ({@link TintedTextures}) with the tint multiplied into the model's colour.
 */
public final class CompanionTint {
    /** The tint for this frame, {@code 0xFFRRGGBB}. Absent: drawn as normal. */
    public static final ContextKey<Integer> TINT = new ContextKey<>(StarterPets.id("tint"));
    /** How much its greyscale texture is lightened (its species' {@code lighten}); set with {@link #TINT}. */
    public static final ContextKey<Float> LIGHTEN = new ContextKey<>(StarterPets.id("lighten"));
    /** How the starter screen's preview mobs, which aren't companions, are drawn. */
    private static final Map<Entity, Look> PREVIEWS = new WeakHashMap<>();

    /** A tint ({@code 0xFFRRGGBB}) and how much to lighten the texture under it. */
    record Look(int tint, float lighten) {
        static @Nullable Look of(CompanionSpecies species, String colour) {
            int tint = species.tint(colour);
            // White is its own look: drawn as normal.
            return tint == -1 || tint == 0xFFFFFFFF ? null : new Look(tint, species.colours().orElseThrow().lighten());
        }
    }

    private CompanionTint() {}

    /** Shows the preview mob {@code entity} in {@code colour} of {@code species} (as normal if it isn't a tint). */
    public static void setPreview(Entity entity, CompanionSpecies species, String colour) {
        Look look = Look.of(species, colour);
        if (look == null) PREVIEWS.remove(entity);
        else PREVIEWS.put(entity, look);
    }

    /** How {@code entity} is tinted, or null for not at all. */
    static @Nullable Look of(Entity entity) {
        Look preview = PREVIEWS.get(entity);
        if (preview != null) return preview;
        if (!Companions.isCompanion(entity)) return null;
        CompanionData data = Companions.data(entity);
        if (data.colour.isEmpty()) return null;
        return SpeciesRegistry.client().get(data.species).map(s -> Look.of(s, data.colour)).orElse(null);
    }

    /** {@code base} with the tint for {@code state} multiplied in (used by the mixin). */
    public static int apply(LivingEntityRenderState state, int base) {
        Integer tint = state.getRenderData(TINT);
        return tint == null ? base : ARGB.multiply(base, tint);
    }

    /** The texture to draw {@code state} with: a greyscale copy when it's tinted (used by the mixin). */
    public static Identifier texture(LivingEntityRenderState state, Identifier texture) {
        if (state.getRenderData(TINT) == null) return texture;
        Float lighten = state.getRenderData(LIGHTEN);
        return TintedTextures.grey(texture, lighten == null ? 0 : lighten);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void register(RegisterRenderStateModifiersEvent event) {
        event.<LivingEntity, LivingEntityRenderState>registerEntityModifier((Class) LivingEntityRenderer.class, (entity, state) -> {
            Look look = of(entity);
            if (look != null) {
                state.setRenderData(TINT, look.tint());
                state.setRenderData(LIGHTEN, look.lighten());
            }
        });
    }
}

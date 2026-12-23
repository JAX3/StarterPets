package com.jax3.starterpets.mixin;

import com.jax3.starterpets.client.CompanionTint;
import com.jax3.starterpets.client.TintedTextures;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws a companion in its picked tint ({@link CompanionTint}): from a greyscale copy of its texture, with the tint
 * multiplied into the model's colour.
 */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @ModifyVariable(method = "getRenderType", at = @At("STORE"), ordinal = 0)
    private Identifier starterpets$greyTexture(Identifier texture, LivingEntityRenderState state) {
        return state.getRenderData(CompanionTint.TINT) != null ? TintedTextures.grey(texture) : texture;
    }

    @Inject(method = "getModelTint", at = @At("RETURN"), cancellable = true)
    private void starterpets$tint(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
        int tinted = CompanionTint.apply(state, cir.getReturnValueI());
        if (tinted != cir.getReturnValueI()) cir.setReturnValue(tinted);
    }
}

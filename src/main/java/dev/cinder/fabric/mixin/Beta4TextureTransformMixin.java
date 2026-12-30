/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.source.GlintManager;
import net.minecraft.client.render.TextureTransform;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureTransform.class)
public abstract class Beta4TextureTransformMixin {
   @Inject(method = "getGlintTransformation", at = @At("HEAD"), cancellable = true)
   private static void cinder$beta4$glintScale(float scale, CallbackInfoReturnable<Matrix4f> cir) {
      Matrix4f fitted = GlintManager.transform(scale);
      if (fitted != null) {
         cir.setReturnValue(fitted);
      }
   }
}

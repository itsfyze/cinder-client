/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.source.GlintCover;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderLayers.class)
public abstract class Beta4GlintLayersMixin {
   @Inject(method = "glint", at = @At("HEAD"), cancellable = true, require = 0)
   private static void cinder$beta4$glint(CallbackInfoReturnable<RenderLayer> cir) {
      RenderLayer layer = GlintCover.glint();
      if (layer != null) {
         cir.setReturnValue(layer);
      }
   }

   @Inject(method = "glintTranslucent", at = @At("HEAD"), cancellable = true, require = 0)
   private static void cinder$beta4$glintTranslucent(CallbackInfoReturnable<RenderLayer> cir) {
      RenderLayer layer = GlintCover.translucent();
      if (layer != null) {
         cir.setReturnValue(layer);
      }
   }

   @Inject(method = "entityGlint", at = @At("HEAD"), cancellable = true, require = 0)
   private static void cinder$beta4$entityGlint(CallbackInfoReturnable<RenderLayer> cir) {
      RenderLayer layer = GlintCover.entity();
      if (layer != null) {
         cir.setReturnValue(layer);
      }
   }

   @Inject(method = "armorEntityGlint", at = @At("HEAD"), cancellable = true, require = 0)
   private static void cinder$beta4$armorEntityGlint(CallbackInfoReturnable<RenderLayer> cir) {
      RenderLayer layer = GlintCover.armor();
      if (layer != null) {
         cir.setReturnValue(layer);
      }
   }
}

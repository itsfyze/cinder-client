/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.source.ItemAuraRenderer;
import net.minecraft.client.render.command.RenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderDispatcher.class)
public abstract class Beta4RenderDispatcherMixin {
   @Inject(method = "render", at = @At("TAIL"))
   private void cinder$beta4$afterFeatures(CallbackInfo ci) {
      try {
         ItemAuraRenderer.afterFeatures();
             } catch (RuntimeException failure) {
          ItemAuraRenderer.reportFailure(failure);
       }
   }
}

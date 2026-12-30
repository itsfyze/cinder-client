/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import dev.cinder.expansion.ExpansionBridge;
import dev.cinder.expansion.source.GlintCover;
import java.util.SequencedMap;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BufferBuilderStorage.class)
public abstract class Beta4BufferBuilderStorageMixin {
   @Shadow
   @Final
   private Immediate entityVertexConsumers;

   @Inject(method = "<init>", at = @At("TAIL"), require = 0)
   private void cinder$beta4$glintBuffers(int threads, CallbackInfo ci) {
      try {
         SequencedMap<RenderLayer, BufferAllocator> buffers = ((Beta4ImmediateAccessor)this.entityVertexConsumers).cinder$beta4$layerBuffers();

         for (RenderLayer layer : GlintCover.layers()) {
            buffers.putIfAbsent(layer, new BufferAllocator(layer.getExpectedBufferSize()));
         }
      } catch (RuntimeException e) {
         ExpansionBridge.LOG.warn("Could not reserve buffers for the covering glint", e);
      }
   }
}

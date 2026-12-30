/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net/minecraft/client/render/VertexConsumers$Dual")
public interface Beta4DualConsumerAccessor {
   @Accessor("first")
   VertexConsumer cinder$beta4$first();

   @Accessor("second")
   VertexConsumer cinder$beta4$second();
}

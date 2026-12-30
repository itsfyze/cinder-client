/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import net.minecraft.client.render.OverlayVertexConsumer;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OverlayVertexConsumer.class)
public interface Beta4OverlayConsumerAccessor {
   @Accessor("delegate")
   VertexConsumer cinder$beta4$delegate();
}

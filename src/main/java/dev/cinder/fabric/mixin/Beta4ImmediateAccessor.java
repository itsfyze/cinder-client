/* Mapped from SoberClient Free, Violet, GPL-3.0-or-later. */
package dev.cinder.fabric.mixin;

import java.util.SequencedMap;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Immediate.class)
public interface Beta4ImmediateAccessor {
   @Accessor("allocator")
   BufferAllocator cinder$allocator();

   @Accessor("layerBuffers")
   SequencedMap<RenderLayer, BufferAllocator> cinder$beta4$layerBuffers();
}

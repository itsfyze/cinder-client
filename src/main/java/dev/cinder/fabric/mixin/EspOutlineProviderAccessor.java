package dev.cinder.fabric.mixin;

import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OutlineVertexConsumerProvider.class)
public interface EspOutlineProviderAccessor {
    @Accessor("plainDrawer")
    VertexConsumerProvider.Immediate cinder$plainDrawer();
}

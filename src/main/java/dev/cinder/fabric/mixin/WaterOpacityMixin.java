package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cinder.fabric.effects.AmbienceWaterRenderer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.FluidRenderer;
import net.minecraft.fluid.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FluidRenderer.class)
abstract class WaterOpacityMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/block/FluidRenderer;vertex(Lnet/minecraft/client/render/VertexConsumer;FFFFFFFFI)V"))
    private void cinder$waterAlpha(FluidRenderer renderer, VertexConsumer consumer, float x, float y, float z,
                                   float red, float green, float blue, float u, float v, int light,
                                   Operation<Void> original, @Local(argsOnly = true) FluidState fluid) {
        int alpha = AmbienceWaterRenderer.alpha(fluid);
        if (alpha == 255) {
            original.call(renderer, consumer, x, y, z, red, green, blue, u, v, light);
            return;
        }
        consumer.vertex(x, y, z).color(red, green, blue, alpha / 255f)
                .texture(u, v).light(light).normal(0f, 1f, 0f);
    }
}

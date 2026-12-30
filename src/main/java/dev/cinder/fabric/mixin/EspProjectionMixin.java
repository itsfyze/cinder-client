package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.EspScreenRenderer;
import net.minecraft.client.render.*;
import net.minecraft.client.util.ObjectAllocator;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
abstract class EspProjectionMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void cinder$captureProjection(ObjectAllocator allocator, RenderTickCounter ticks, boolean outline,
            Camera camera, Matrix4f view, Matrix4f basicProjection, Matrix4f projection,
            GpuBufferSlice fog, Vector4f fogColor, boolean renderSky, CallbackInfo ci) {
        EspScreenRenderer.capture(camera, view, projection, ticks.getTickProgress(false));
    }
}

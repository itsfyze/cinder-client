package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.state.WeatherRenderState;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherRendering.class)
abstract class OptimizerWorldMixin {
    @Inject(method = "renderPrecipitation", at = @At("HEAD"), cancellable = true)
    private void cinder$hidePrecipitation(VertexConsumerProvider buffers, Vec3d camera, WeatherRenderState weather, CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("weather")) callback.cancel();
    }
}

@Mixin(InGameOverlayRenderer.class)
abstract class OptimizerBackgroundMixin {
    @Inject(method = "renderInWallOverlay", at = @At("HEAD"), cancellable = true)
    private static void cinder$hideWallTexture(CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("background_tint")) callback.cancel();
    }

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void cinder$hideWaterTexture(CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("background_tint")) callback.cancel();
    }
}

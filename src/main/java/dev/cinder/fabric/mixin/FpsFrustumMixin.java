package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldRenderer.class)
abstract class FpsFrustumMixin {
    @Inject(method = "setupFrustum", at = @At("RETURN"))
    private void cinder$captureEffectFrustum(Matrix4f projection, Matrix4f view, Vec3d camera,
                                             CallbackInfoReturnable<Frustum> result) {
        FabricVisualRuntime.effectFrustum(result.getReturnValue());
    }
}

package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import dev.cinder.fabric.effects.CustomFireOverlay;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
abstract class FireOverlayMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void cinder$hideFire(MatrixStack matrices, VertexConsumerProvider buffers, Sprite sprite,
                                        CallbackInfo ci) {
        if (FabricVisualRuntime.optimizerHides("fire_overlay") || CustomFireOverlay.draw(matrices, buffers, sprite)) {
            ci.cancel();
        }
    }

    @ModifyArg(method = "renderFireOverlay", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"), index = 1)
    private static float cinder$lowerFire(float y) {
        return FabricVisualRuntime.lowerFire(y);
    }

    @ModifyConstant(method = "renderFireOverlay", constant = @Constant(floatValue = 0.9f))
    private static float cinder$fireOpacity(float alpha) {
        return FabricVisualRuntime.fireOpacity(alpha);
    }
}


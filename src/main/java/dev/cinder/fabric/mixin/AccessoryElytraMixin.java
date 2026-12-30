package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.BackAccessoriesFeature;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ElytraFeatureRenderer.class)
abstract class AccessoryElytraMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;"
            + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I"
            + "Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void cinder$replaceElytra(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                      BipedEntityRenderState state, float limbAngle, float limbDistance,
                                      CallbackInfo callback) {
        if (state instanceof PlayerEntityRenderState player && BackAccessoriesFeature.replaceElytra(player)) {
            callback.cancel();
        }
    }
}

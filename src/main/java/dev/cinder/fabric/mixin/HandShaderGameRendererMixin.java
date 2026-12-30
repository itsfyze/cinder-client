package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cinder.fabric.effects.HandShaderRenderer;
import dev.cinder.visuals.FreecamModule;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class HandShaderGameRendererMixin {
    @WrapOperation(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"))
    private boolean cinder$freecamHands(Perspective perspective, Operation<Boolean> original) {
        var freecam = FreecamModule.instance;
        return freecam != null && freecam.active() ? freecam.showHands : original.call(perspective);
    }

    @WrapOperation(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(FLnet/minecraft/client/util/math/MatrixStack;"
                    + "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
                    + "Lnet/minecraft/client/network/ClientPlayerEntity;I)V"))
    private void cinder$collectHands(HeldItemRenderer renderer, float progress, MatrixStack matrices,
                                     OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, Operation<Void> original) {
        HandShaderRenderer.capture(() -> original.call(renderer, progress, matrices, queue, player, light));
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V"))
    private void cinder$compositeHands(CallbackInfo callback) {
        HandShaderRenderer.composite();
    }
}

package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cinder.visuals.AspectModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.Window;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class AspectProjectionMixin {
    @Shadow @Final private MinecraftClient client;

    @WrapOperation(
        method = {"renderWorld", "getProjectionMatrix"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;")
    )
    private Matrix4f cinder$aspectWorld(GameRenderer renderer, float fov, Operation<Matrix4f> original) {
        Matrix4f matrix = original.call(renderer, fov);
        Window window = this.client.getWindow();
        if (matrix != null && window != null && window.getFramebufferHeight() > 0) {
            float screen = (float) window.getFramebufferWidth() / (float) window.getFramebufferHeight();
            float wanted = AspectModule.aspect(screen);
            if (wanted != screen) matrix.scaleLocal(screen / wanted, 1.0F, 1.0F);
        }
        return matrix;
    }
}

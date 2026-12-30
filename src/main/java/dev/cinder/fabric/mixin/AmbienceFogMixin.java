package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.ByteBuffer;

@Mixin(FogRenderer.class)
abstract class AmbienceFogMixin {
    @WrapOperation(method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;"
            + "FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;"
                    + "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"))
    private void cinder$useConfiguredFog(FogRenderer renderer, ByteBuffer data, int offset, Vector4f color,
                                         float start, float end, float viewStart, float viewEnd, float sky, float clouds,
                                         Operation<Void> original, @Local(argsOnly = true) Camera camera) {
        var settings = FabricVisualRuntime.ambience();
        if (settings != null && settings.fog && camera.getSubmersionType() == CameraSubmersionType.NONE &&
                !(camera.getFocusedEntity() instanceof LivingEntity living &&
                        (living.hasStatusEffect(StatusEffects.BLINDNESS) || living.hasStatusEffect(StatusEffects.DARKNESS)))) {
            end = Math.max(1f, settings.fogEnd);
            start = Math.clamp(settings.fogStart, 0f, end - .5f);
        }
        original.call(renderer, data, offset, color, start, end, viewStart, viewEnd, sky, clouds);
    }
}

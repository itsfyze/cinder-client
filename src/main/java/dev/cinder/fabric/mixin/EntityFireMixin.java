package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cinder.fabric.effects.CustomFireOverlay;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.FireCommandRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.texture.AtlasManager;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FireCommandRenderer.class)
abstract class EntityFireMixin {
    @WrapOperation(method = "render(Lnet/minecraft/client/render/command/BatchingRenderCommandQueue;"
            + "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/texture/AtlasManager;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/command/FireCommandRenderer;"
                    + "render(Lnet/minecraft/client/util/math/MatrixStack$Entry;Lnet/minecraft/client/render/VertexConsumerProvider;"
                    + "Lnet/minecraft/client/render/entity/state/EntityRenderState;Lorg/joml/Quaternionf;"
                    + "Lnet/minecraft/client/texture/AtlasManager;)V"))
    private void cinder$drawEntityFire(FireCommandRenderer renderer, MatrixStack.Entry entry, VertexConsumerProvider buffers,
                                       EntityRenderState entity, Quaternionf rotation, AtlasManager atlases,
                                       Operation<Void> original) {
        if (!CustomFireOverlay.drawEntity(entry, buffers, entity, rotation, atlases)) {
            original.call(renderer, entry, buffers, entity, rotation, atlases);
        }
    }
}

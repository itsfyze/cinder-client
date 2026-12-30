/* Entity mask framebuffer routing adapted from Meteor Client WorldRendererMixin.
 * Copyright (c) Meteor Development. GPL-3.0.
 * Commit 48030717dc0d4898a195a713fb048bf597fc5b54.
 */
package dev.cinder.fabric.mixin;
import dev.cinder.fabric.effects.EspShaderRuntime;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.Handle;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
abstract class EspShaderWorldMixin {
    @Shadow private Framebuffer entityOutlineFramebuffer;
    @Shadow @Final private DefaultFramebufferSet framebufferSet;
    @Inject(method="pushEntityRenders", at=@At("TAIL"))
    private void cinder$mask(MatrixStack matrices, WorldRenderState state, OrderedRenderCommandQueue queue, CallbackInfo ci) {
        var renderer = EspShaderRuntime.begin();
        if (renderer == null) return;
        Framebuffer previous = entityOutlineFramebuffer;
        Handle<Framebuffer> previousHandle = framebufferSet.entityOutlineFramebuffer;
        try {
            entityOutlineFramebuffer = renderer.framebuffer();
            framebufferSet.entityOutlineFramebuffer = renderer::framebuffer;
            EspShaderRuntime.noteQueued(renderer.enqueue(state, matrices));
        } finally {
            entityOutlineFramebuffer = previous;
            framebufferSet.entityOutlineFramebuffer = previousHandle;
        }
    }
    @Inject(method="method_62214", at=@At(value="INVOKE", target="Lnet/minecraft/client/render/OutlineVertexConsumerProvider;draw()V"))
    private void cinder$submitMask(CallbackInfo ci) {
        var renderer = EspShaderRuntime.get();
        if (renderer == null || !EspShaderRuntime.active()) return;
        Framebuffer previous = entityOutlineFramebuffer;
        Handle<Framebuffer> previousHandle = framebufferSet.entityOutlineFramebuffer;
        try {
            entityOutlineFramebuffer = renderer.framebuffer();
            framebufferSet.entityOutlineFramebuffer = renderer::framebuffer;
            renderer.submit();
            EspShaderRuntime.noteSubmitted();
        } finally {
            entityOutlineFramebuffer = previous;
            framebufferSet.entityOutlineFramebuffer = previousHandle;
        }
    }
}

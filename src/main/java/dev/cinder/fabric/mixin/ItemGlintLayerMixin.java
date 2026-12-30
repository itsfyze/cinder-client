package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.ItemGlintRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderLayer.class)
abstract class ItemGlintLayerMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void cinder$drawItemGlint(BuiltBuffer vertices, CallbackInfo callback) {
        RenderLayer layer = (RenderLayer) (Object) this;
        if (layer.getRenderPipeline() != RenderPipelines.GLINT || dev.cinder.expansion.ExpansionBridge.glintActive()) return;
        var replacement = ItemGlintRenderer.replacement(layer);
        if (replacement == null) return;
        replacement.draw(vertices);
        callback.cancel();
    }
}

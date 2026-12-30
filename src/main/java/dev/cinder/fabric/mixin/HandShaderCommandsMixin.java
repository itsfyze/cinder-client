package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.HandShaderRenderer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(BatchingRenderCommandQueue.class)
abstract class HandShaderCommandsMixin {
    @Inject(method = "submitItem", at = @At("HEAD"))
    private void cinder$captureItem(MatrixStack matrices, ItemDisplayContext display, int light, int overlay,
                                     int outline, int[] tints, List<BakedQuad> quads, RenderLayer layer,
                                     ItemRenderState.Glint glint, CallbackInfo callback) {
        HandShaderRenderer.item(matrices, display, light, overlay, tints, quads, layer);
    }

    @Inject(method = "submitModelPart", at = @At("HEAD"))
    private void cinder$captureArm(ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay,
                                    Sprite sprite, boolean sheeted, boolean glint, int color,
                                    ModelCommandRenderer.CrumblingOverlayCommand crumbling, int outline, CallbackInfo callback) {
        HandShaderRenderer.modelPart(part, matrices, layer, light, overlay, sprite, sheeted, color, crumbling);
    }
}

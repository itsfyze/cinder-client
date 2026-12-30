package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class OptimizerHudMixin {
    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
            at = @At("HEAD"), cancellable = true)
    private void cinder$scoreboard(DrawContext context, RenderTickCounter ticks, CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("scoreboard")) callback.cancel();
    }

    @Inject(method = "renderTitleAndSubtitle", at = @At("HEAD"), cancellable = true)
    private void cinder$title(DrawContext context, RenderTickCounter ticks, CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("title")) callback.cancel();
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true)
    private void cinder$heldName(DrawContext context, CallbackInfo callback) {
        if (FabricVisualRuntime.optimizerHides("hotbar_text")) callback.cancel();
    }
}

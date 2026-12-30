package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderMenuArt;
import dev.cinder.fabric.menu.CinderTransit;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class CinderMenuBackgroundMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void cinder$transit(DrawContext ctx, int x, int y, float delta, CallbackInfo ci) {
        if (!CinderTransit.ownsBackground((Screen) (Object) this)) return;
        CinderMenuArt.background(ctx);
        ci.cancel();
    }

    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void cinder$menuBackground(DrawContext ctx, float delta, CallbackInfo ci) {
        if (MinecraftClient.getInstance().world != null) return;
        CinderMenuArt.background(ctx);
        ci.cancel();
    }
}

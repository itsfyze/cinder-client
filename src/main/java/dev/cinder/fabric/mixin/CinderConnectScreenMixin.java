package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderTransit;
import dev.cinder.fabric.ui.CinderOverlay;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
abstract class CinderConnectScreenMixin implements CinderOverlay {
    @Inject(method = "init", at = @At("TAIL"))
    private void cinder$positionCancel(CallbackInfo ci) {
        Screen screen = (Screen) (Object) this;
        for (var child : screen.children()) {
            if (child instanceof ButtonWidget button && ScreenTexts.CANCEL.equals(button.getMessage()))
                CinderTransit.position(button, screen.width, screen.height);
        }
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawCenteredTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"))
    private void cinder$status(DrawContext ctx, TextRenderer font, Text status, int center, int y, int color) {
        CinderTransit.status(ctx, font, status, null, Float.NaN, true, 0);
    }
}

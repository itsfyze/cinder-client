package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderTransit;
import dev.cinder.fabric.ui.CinderOverlay;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProgressScreen.class)
abstract class CinderProgressMixin implements CinderOverlay {
    @Shadow private Text title;
    @Shadow private Text task;
    @Shadow private int progress;
    @Shadow private boolean done;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void cinder$progress(DrawContext ctx, int x, int y, float delta, CallbackInfo ci) {
        if (done || ((Object) this).getClass() != ProgressScreen.class) return;
        var screen = (ProgressScreen) (Object) this;
        float amount = progress > 0 && progress <= 100 ? progress / 100f : Float.NaN;
        CinderTransit.status(ctx, screen.getTextRenderer(), title, task, amount, false, 0);
        ci.cancel();
    }
}

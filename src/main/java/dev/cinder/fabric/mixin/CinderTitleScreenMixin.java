package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace only vanilla title screens, preserving all in-game and modded screens. */
@Mixin(MinecraftClient.class)
abstract class CinderTitleScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void cinder$useTitle(Screen requested, CallbackInfo ci) {
        if (requested != null && requested.getClass() == TitleScreen.class) {
            ci.cancel();
            ((MinecraftClient)(Object)this).setScreen(new CinderTitleScreen());
        }
    }

    @Inject(method = "setScreen", at = @At("TAIL"))
    private void cinder$replaceImplicitTitle(Screen requested, CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient)(Object)this;
        if (requested == null && client.currentScreen != null &&
                client.currentScreen.getClass() == TitleScreen.class) {
            client.setScreen(new CinderTitleScreen());
        }
    }
}

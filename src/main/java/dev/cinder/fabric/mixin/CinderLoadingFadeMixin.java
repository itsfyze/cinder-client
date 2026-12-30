package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(SplashOverlay.class)
abstract class CinderLoadingFadeMixin {
    @ModifyConstant(method = "render", constant = @Constant(floatValue = 1000f))
    private float cinder$shortenCompletedFade(float vanilla) {
        return FabricVisualRuntime.optimizerHides("loading_fade") ? 200f : vanilla;
    }
}


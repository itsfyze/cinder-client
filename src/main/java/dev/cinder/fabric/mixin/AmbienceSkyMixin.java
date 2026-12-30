package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.AuroraSkyRenderer;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
abstract class AmbienceSkyMixin {
    @Inject(method = "renderTopSky", at = @At("TAIL"))
    private void cinder$renderAurora(int color, CallbackInfo ci) {
        AuroraSkyRenderer.draw();
    }
}

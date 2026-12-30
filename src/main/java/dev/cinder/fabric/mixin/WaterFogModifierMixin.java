package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.WaterFogModifier;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WaterFogModifier.class)
abstract class WaterFogModifierMixin {
    @Inject(method = "applyStartEndModifier", at = @At("TAIL"))
    private void cinder$underwaterClarity(FogData fog, Camera camera, ClientWorld world, float viewDistance,
                                         RenderTickCounter ticks, CallbackInfo callback) {
        if (dev.cinder.expansion.source.ClearView.clearWater()) return;
        var settings = FabricVisualRuntime.ambience();
        if (settings == null || !settings.water || !Float.isFinite(fog.environmentalEnd) || fog.environmentalEnd <= 0
                || (camera.getFocusedEntity() instanceof LivingEntity living
                && (living.hasStatusEffect(StatusEffects.BLINDNESS) || living.hasStatusEffect(StatusEffects.DARKNESS)))) {
            return;
        }
        // Sodium reads the calculated FogData separately from vanilla's uniform buffer.
        fog.environmentalEnd *= 1f + 2f * Math.clamp(settings.waterClarity, 0f, 1f);
    }
}

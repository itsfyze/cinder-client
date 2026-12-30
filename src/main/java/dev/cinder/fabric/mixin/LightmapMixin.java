package dev.cinder.fabric.mixin;

import dev.cinder.fabric.effects.FabricVisualRuntime;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LightmapTextureManager.class)
abstract class LightmapMixin {
    private static final String LIGHTMAP_FLOAT = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)"
            + "Lcom/mojang/blaze3d/buffers/Std140Builder;";

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = LIGHTMAP_FLOAT, ordinal = 3))
    private float cinder$nightVision(float vanilla) {
        return FabricVisualRuntime.lightmapNightVision(vanilla);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = LIGHTMAP_FLOAT, ordinal = 6))
    private float cinder$gamma(float vanilla) {
        return FabricVisualRuntime.lightmapGamma(vanilla);
    }
}


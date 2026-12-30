package dev.cinder.fabric.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.cinder.fabric.effects.AmbienceWaterRenderer;
import net.minecraft.fluid.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
abstract class SodiumWaterOpacityMixin {
    @ModifyArg(method = "updateQuad", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/api/util/ColorARGB;toABGR(I)I"), require = 0)
    private int cinder$waterMaterial(int argb, @Local(argsOnly = true) FluidState fluid) {
        return AmbienceWaterRenderer.sodiumColor(fluid, argb);
    }
}

package dev.cinder.fabric.mixin;

import dev.cinder.visuals.XrayModule;
import net.minecraft.client.render.chunk.ChunkOcclusionDataBuilder;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkOcclusionDataBuilder.class)
abstract class XrayOcclusionMixin {
    @Inject(method = "markClosed", at = @At("HEAD"), cancellable = true)
    private void cinder$keepSectionsVisible(BlockPos position, CallbackInfo ci) {
        if (XrayModule.isActive() || dev.cinder.visuals.FreecamModule.active != null && dev.cinder.visuals.FreecamModule.active.active()) ci.cancel();
    }
}

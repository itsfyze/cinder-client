package dev.cinder.fabric.mixin;

import dev.cinder.visuals.XrayModule;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractTerrainRenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.BlockRenderInfo;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainRenderContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractTerrainRenderContext.class, remap = false)
abstract class XrayIndigoMixin {
    @Shadow @Final protected BlockRenderInfo blockInfo;

    @Inject(method = "bufferQuad", at = @At("HEAD"), cancellable = true)
    private void cinder$filterTerrainQuad(MutableQuadViewImpl quad, CallbackInfo ci) {
        if (!((Object) this instanceof TerrainRenderContext) || !XrayModule.isActive()) return;
        int style = XrayModule.terrainStyle(blockInfo.blockState, blockInfo.blockPos, blockInfo.blockView);
        if (style == 0) ci.cancel();
        else XrayModule.styleQuad(quad, style);
    }
}

package dev.cinder.fabric.mixin;

import dev.cinder.visuals.XrayModule;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional Sodium 0.8.15 block model hook. No Sodium classes are linked by Cinder. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
abstract class XraySodiumBlockMixin {
    @Unique private int cinder$style = 100;
    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void cinder$xraySodiumModel(BlockStateModel model, BlockState state, BlockPos pos,
            BlockPos origin, CallbackInfo ci) {
        var level = ((XraySodiumLevelAccessor) this).cinder$getLevel();
        cinder$style = XrayModule.terrainStyle(state, pos, level);
        if (cinder$style == 0) ci.cancel();
    }
    @Inject(method = "processQuad", at = @At("HEAD"), remap = false)
    private void cinder$fadeTerrainQuad(@Coerce Object nativeQuad, CallbackInfo ci) {
        if (cinder$style == 100) return;
        MutableQuadView quad;
        try {
            quad = (MutableQuadView) SodiumQuadWrapper.GET_WRAPPER.invoke(nativeQuad);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot access Sodium terrain quad", failure);
        }
        XrayModule.styleQuad(quad, cinder$style);
    }

    private static final class SodiumQuadWrapper {
        private static final java.lang.reflect.Method GET_WRAPPER = resolve();

        private static java.lang.reflect.Method resolve() {
            try {
                return Class.forName("net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl")
                        .getMethod("getWrapper");
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Missing Sodium terrain quad wrapper", failure);
            }
        }
    }
}

package dev.cinder.fabric.mixin;

import dev.cinder.fabric.menu.CinderMenuArt;
import dev.cinder.fabric.menu.CinderTransit;
import dev.cinder.fabric.ui.CinderOverlay;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.world.ClientChunkLoadProgress;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class CinderTerrainMixin implements CinderOverlay {
    @Shadow private ClientChunkLoadProgress chunkLoadProgress;
    @Shadow @Final private static Text DOWNLOADING_TERRAIN_TEXT;

    // Draw after the vanilla narration timer. Keep dimension backgrounds, tick and close logic.
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientChunkLoadProgress;getChunkLoadMap()Lnet/minecraft/world/chunk/ChunkLoadMap;"),
            cancellable = true)
    private void cinder$terrain(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        var screen = (LevelLoadingScreen) (Object) this;
        var map = chunkLoadProgress.getChunkLoadMap();
        int w = screen.width, h = screen.height;
        float u = CinderMenuArt.unit(w, h);
        int size = map == null ? 0 : (map.getRadius() * 2 + 1) * 2;
        int reserve = size <= 2 ? 0 : Math.round(70 * u);
        float progress = chunkLoadProgress.hasProgress() ? chunkLoadProgress.getLoadProgress() : Float.NaN;
        CinderTransit.status(ctx, screen.getTextRenderer(), DOWNLOADING_TERRAIN_TEXT, null, progress, false, reserve);
        if (reserve > 0) {
            float scale = Math.min(u, 56 * u / size);
            var matrices = ctx.getMatrices();
            matrices.pushMatrix();
            matrices.translate(w * .5f, (h - reserve) * .5f + 115 * u);
            matrices.scale(scale, scale);
            LevelLoadingScreen.drawChunkMap(ctx, 0, 0, 2, 0, map);
            matrices.popMatrix();
        }
        ci.cancel();
    }
}

package dev.cinder.fabric.mixin;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.io.InputStream;

@Mixin(SplashOverlay.class)
abstract class CinderLoadingOverlayMixin {
    @Shadow @Final private ResourceReload reload;
    @Unique private int cinder$alpha;
    @Unique private static final Identifier BACKDROP = Identifier.of("cinder", "bootstrap/loading");
    @Unique private static final Identifier LOGO = Identifier.of("cinder", "bootstrap/flame");
    @Unique private static final Identifier NAME = Identifier.of("cinder", "bootstrap/wordmark");
    @Unique private static final Identifier SUB = Identifier.of("cinder", "bootstrap/subtitle");
    @Unique private static final Identifier DIGITS = Identifier.of("cinder", "bootstrap/digits");
    @Unique private static final Identifier STRIP = Identifier.of("cinder", "bootstrap/strip");
    @Unique private static boolean ready;
    @Unique private boolean logged;

    @ModifyArg(method="render", at=@At(value="INVOKE", target="Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"), index=4)
    private int cinder$backgroundColor(int color) {
        return ready ? (color & 0xFF000000) | 0x080311 : color;
    }

    @ModifyArg(method="render", at=@At(value="INVOKE", target="Lcom/mojang/blaze3d/systems/CommandEncoder;clearColorTexture(Lcom/mojang/blaze3d/textures/GpuTexture;I)V"), index=1)
    private int cinder$clearColor(int color) {
        return ready ? 0xFF080311 : color;
    }

    @Redirect(method="render", at=@At(value="INVOKE", target="Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIIIIII)V"))
    private void cinder$vanillaLogo(DrawContext ctx, com.mojang.blaze3d.pipeline.RenderPipeline pipeline,
            Identifier texture, int x, int y, float u, float v, int width, int height,
            int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color) {
        cinder$alpha = color >>> 24;
        if (!ready) ctx.drawTexture(pipeline,texture,x,y,u,v,width,height,regionWidth,regionHeight,textureWidth,textureHeight,color);
    }

    @Inject(method="renderProgressBar", at=@At("HEAD"), cancellable=true)
    private void cinder$hideVanillaBar(DrawContext ctx, int left, int top, int right, int bottom, float opacity, CallbackInfo ci) {
        if (ready) ci.cancel();
    }

    @Inject(method="init", at=@At("TAIL"))
    private static void cinder$registerBootstrap(TextureManager manager, CallbackInfo ci) {
        ready = false;
        try {
            cinder$texture(manager, BACKDROP, "clean_wave");
            cinder$texture(manager, LOGO, "logo");
            cinder$texture(manager, NAME, "title_wordmark");
            cinder$texture(manager, SUB, "subtitle_wordmark");
            cinder$texture(manager, DIGITS, "loading_digits");
            cinder$texture(manager, STRIP, "connect_bar_fill");
            ready = true;
        } catch (Exception ex) {
            dev.cinder.fabric.CinderLog.warn("loading", "Could not register loading artwork", ex);
        }
    }

    @Unique
    private static void cinder$texture(TextureManager manager, Identifier id, String name) throws java.io.IOException {
        String path = "/assets/cinder/textures/gui/title/" + name + ".png";
        try (InputStream stream = CinderLoadingOverlayMixin.class.getResourceAsStream(path)) {
            if (stream == null) throw new java.io.FileNotFoundException(path);
            NativeImage pixels = NativeImage.read(stream);
            NativeImageBackedTexture texture = null;
            try {
                texture = new NativeImageBackedTexture(() -> name, pixels);
                manager.registerTexture(id, texture);
            } catch (RuntimeException | Error error) {
                if (texture == null) pixels.close();
                else texture.close();
                throw error;
            }
        }
    }

    @Inject(method="render", at=@At("TAIL"))
    private void cinder$render(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        // Vanilla computes opacity, including shorter fades from the optimizer.
        if (!ready || cinder$alpha == 0) return;
        ctx.createNewRootLayer();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float u = dev.cinder.fabric.menu.CinderMenuArt.unit(w, h);
        int center = w / 2, top = (h - Math.round(158 * u)) / 2;
        // Keep the wave opaque until the foreground has faded. The next screen may have its own logo.
        int waveAlpha = Math.min(255, cinder$alpha * 2);
        int foreground = Math.max(0, cinder$alpha * 2 - 255);
        double cover = Math.max(w / 1671.0, h / 941.0);
        int cw = (int) Math.ceil(1671 * cover), ch = (int) Math.ceil(941 * cover);
        var pipeline = RenderPipelines.GUI_TEXTURED;
        ctx.drawTexture(pipeline, BACKDROP, (w - cw) / 2, (h - ch) / 2, 0f, 0f, cw, ch, 1671, 941, 1671, 941, (waveAlpha << 24) | 0xFFFFFF);
        if (foreground == 0) return;
        int tint = (foreground << 24) | 0xFFFFFF;
        int width = Math.round(58 * u);
        ctx.drawTexture(pipeline, LOGO, center - width / 2, top, 0f, 0f, width, Math.round(73 * u), 256, 320, 256, 320, tint);
        width = Math.round(146 * u);
        ctx.drawTexture(pipeline, NAME, center - width / 2, top + Math.round(75 * u), 0f, 0f,
                width, Math.round(22 * u), 1200, 180, 1200, 180, tint);
        width = Math.round(130 * u);
        ctx.drawTexture(pipeline, SUB, center - width / 2, top + Math.round(96 * u), 0f, 0f,
                width, Math.round(14 * u), 900, 96, 900, 96, tint);
        int bw = Math.round(170 * u), bh = Math.max(2, Math.round(3 * u)), bx = center - bw / 2;
        int by = top + Math.round(128 * u);
        ctx.fill(bx, by, bx + bw, by + bh, (foreground << 24) | 0x392C42);
        float raw = reload.getProgress();
        if (!Float.isFinite(raw)) return;
        float value = Math.clamp(raw, 0f, 1f);
        int filled = Math.round(bw * value);
        if (filled > 0) ctx.drawTexture(pipeline, STRIP, bx, by, 18f, 16f,
                filled, bh, Math.max(1, Math.round(value * 604)), 8, 640, 40, tint);
        int baseline = by + Math.round(13 * u);
        int dh = Math.round(14 * u), dw = Math.round(11 * u);
        int percent = (int) (value * 100);
        int digits = percent == 100 ? 4 : percent < 10 ? 2 : 3;
        int cursor = center + (digits - 2) * dw / 2;
        for (int digit = 10; ; ) {
            ctx.drawTexture(pipeline, DIGITS, cursor, baseline, digit * 88f, 0f,
                    dw, dh, 44, 52, 1024, 64, tint);
            if (digit != 10 && percent == 0) break;
            digit = percent % 10;
            percent /= 10;
            cursor -= dw;
        }
        if (!logged) {
            dev.cinder.fabric.CinderLog.info("loading", "Cinder splash drawing real reload progress {}", value);
            logged = true;
        }
    }
}

package dev.cinder.fabric.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.cinder.visuals.HandShaderModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemDisplayContext;

import java.util.List;

public final class HandShaderRenderer implements AutoCloseable {
    private static HandShaderRenderer instance;
    private static boolean capturing;
    private final ClientWorld world;
    private final BufferAllocator allocator = new BufferAllocator(8192);
    private final VertexConsumerProvider.Immediate vertices = VertexConsumerProvider.immediate(allocator);
    private final OrderedRenderCommandQueueImpl queue = new OrderedRenderCommandQueueImpl();
    private final RenderDispatcher dispatcher;
    private final SimpleFramebuffer mask;
    private final SimpleFramebuffer trail;
    private long trailTakenAt;
    private boolean hasGeometry;
    private boolean pending;

    private HandShaderRenderer(MinecraftClient client, int width, int height) {
        world = client.world;
        mask = new SimpleFramebuffer("Cinder hand mask", width, height, true);
        trail = new SimpleFramebuffer("Cinder swing history", width, height, false);
        dispatcher = new RenderDispatcher(queue, client.getBlockRenderManager(), vertices, client.getAtlasManager(),
                NoopOutlineVertexConsumerProvider.INSTANCE, NoopImmediateVertexConsumerProvider.INSTANCE, client.textRenderer);
    }

    public static void tick(MinecraftClient client) {
        if (instance != null && (instance.world != client.world || FabricVisualRuntime.handShader() == null ||
                !client.options.getPerspective().isFirstPerson() || client.options.hudHidden)) stop();
    }

    public static void stop() {
        if (instance == null) return;
        instance.close();
        instance = null;
    }

    public static void capture(Runnable submit) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (FabricVisualRuntime.handShader() == null || client.world == null) {
            submit.run();
            return;
        }
        Framebuffer screen = client.getFramebuffer();
        if (instance == null || instance.world != client.world || instance.mask.textureWidth != screen.textureWidth ||
                instance.mask.textureHeight != screen.textureHeight) {
            stop();
            instance = new HandShaderRenderer(client, screen.textureWidth, screen.textureHeight);
        }
        var renderer = instance;
        renderer.pending = false;
        renderer.hasGeometry = false;
        capturing = true;
        try {
            submit.run();
        } finally {
            capturing = false;
        }
        if (renderer.hasGeometry) renderer.drawMask();
    }

    public static void item(MatrixStack matrices, ItemDisplayContext display, int light, int overlay,
                            int[] tints, List<BakedQuad> quads, RenderLayer layer) {
        if (!capturing) return;
        capturing = false;
        try {
            instance.queue.submitItem(matrices, display, light, overlay, 0, tints, quads, layer, ItemRenderState.Glint.NONE);
            instance.hasGeometry = true;
        } finally {
            capturing = true;
        }
    }

    public static void modelPart(ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay,
                                 Sprite sprite, boolean sheeted, int color,
                                 ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
        if (!capturing) return;
        capturing = false;
        try {
            instance.queue.submitModelPart(part, matrices, layer, light, overlay, sprite, sheeted, false, color, crumbling, 0);
            instance.hasGeometry = true;
        } finally {
            capturing = true;
        }
    }

    private void drawMask() {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                mask.getColorAttachment(), 0, mask.getDepthAttachment(), 1);
        var color = RenderSystem.outputColorTextureOverride;
        var depth = RenderSystem.outputDepthTextureOverride;
        try {
            RenderSystem.outputColorTextureOverride = mask.getColorAttachmentView();
            RenderSystem.outputDepthTextureOverride = mask.getDepthAttachmentView();
            dispatcher.render();
            vertices.draw();
            pending = true;
        } finally {
            queue.onNextFrame();
            RenderSystem.outputColorTextureOverride = color;
            RenderSystem.outputDepthTextureOverride = depth;
        }
    }

    public static void composite() {
        if (instance == null || !instance.pending) return;
        var renderer = instance;
        renderer.pending = false;
        HandShaderModule settings = FabricVisualRuntime.handShader();
        if (settings == null) return;

        var client = MinecraftClient.getInstance();
        long now = System.nanoTime();
        double duration = Math.clamp(settings.trailLength, 0f, 2f) * 1_000_000_000d;
        float opacity = 0f;
        if (settings.swingTrails && renderer.trailTakenAt != 0 && duration > 0d) {
            float age = (float) ((now - renderer.trailTakenAt) / duration);
            opacity = Math.clamp(1f - age, 0f, 1f) * settings.trailOpacity;
        }
        HandShaderComposite.draw(renderer.mask, opacity > 0f ? renderer.trail : renderer.mask,
                client.getFramebuffer(), settings, opacity);
        if (settings.swingTrails && duration > 0d && client.player != null && client.player.handSwinging &&
                now - renderer.trailTakenAt >= Math.max(45_000_000L, (long) (duration * .35))) {
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(renderer.mask.getColorAttachment(),
                    renderer.trail.getColorAttachment(), 0, 0, 0, 0, 0, renderer.mask.textureWidth, renderer.mask.textureHeight);
            renderer.trailTakenAt = now;
        }
    }

    @Override
    public void close() {
        dispatcher.close();
        allocator.close();
        mask.delete();
        trail.delete();
    }
}

/*
 * Model command and quad capture adapted from Meteor Client's WireframeEntityRenderer.
 * Copyright (c) Meteor Development. GPL-3.0.
 * Upstream commit 48030717dc0d4898a195a713fb048bf597fc5b54.
 */
package dev.cinder.fabric.effects;

import dev.cinder.fabric.mixin.Beta4ImmediateAccessor;
import dev.cinder.fabric.mixin.EspOutlineProviderAccessor;
import dev.cinder.visuals.PlayerEspModule;
import dev.cinder.visuals.VisualContext.Vec3;
import dev.cinder.visuals.VisualRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

public final class EspModelCapture {
    private EspModelCapture() {}

    @SuppressWarnings("unchecked")
    public static void draw(PlayerEntity entity, Vec3 position, float delta, PlayerEspModule esp, VisualRenderer output) {
        var client = MinecraftClient.getInstance();
        var queue = new OrderedRenderCommandQueueImpl();
        var renderer = (EntityRenderer<Entity, EntityRenderState>) client.getEntityRenderDispatcher().getRenderer(entity);
        var state = renderer.getAndUpdateRenderState(entity, delta);
        var offset = renderer.getPositionOffset(state);
        var capture = new Capture(position.add(offset.x, offset.y, offset.z), esp, esp.colorFor(entity), output);
        var matrices = new MatrixStack();
        var outlines = new OutlineVertexConsumerProvider();
        var drawer = ((EspOutlineProviderAccessor) outlines).cinder$plainDrawer();
        try (var allocator = ((Beta4ImmediateAccessor) drawer).cinder$allocator();
             var dispatcher = new RenderDispatcher(queue, client.getBlockRenderManager(), capture,
                     client.getAtlasManager(), outlines, capture, client.textRenderer)) {
            renderer.render(state, matrices, queue, client.gameRenderer.getEntityRenderStates().cameraRenderState);
            dispatcher.render();
        } finally {
            queue.clear();
        }
    }

    /** Regression for the duplicate-delegates crash when a renderer unions two consumers. */
    public static void verifyIndependentConsumers(PlayerEspModule esp, VisualRenderer output) {
        var capture = new Capture(new Vec3(0, 0, 0), esp, esp.color, output);
        var layer = RenderLayers.linesTranslucent();
        var first = capture.getBuffer(layer);
        var second = capture.getBuffer(layer);
        if (first == second) throw new AssertionError("Wireframe returned the same delegate for two streams");
        VertexConsumers.union(first, second);
    }

    private static final class Capture extends VertexConsumerProvider.Immediate {
        private final Vec3 origin;
        private final PlayerEspModule esp;
        private final int color;
        private final VisualRenderer output;

        private Capture(Vec3 origin, PlayerEspModule esp, int color, VisualRenderer output) {
            super(null, null);
            this.origin = origin;
            this.esp = esp;
            this.color = color;
            this.output = output;
        }

        @Override public VertexConsumer getBuffer(RenderLayer layer) {
            // Never return the same VertexConsumer to two requests. Vanilla and Sodium
            // combine distinct feature/layer streams through VertexConsumers.union,
            // which rejects equal delegate instances. Independent quad accumulators
            // also avoid corrupting interleaved model and overlay vertex streams.
            boolean isModel = layer.getDrawMode() == com.mojang.blaze3d.vertex.VertexFormat.DrawMode.QUADS &&
                    layer.getVertexFormat() == VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;
            return new CaptureStream(origin, esp, color, output, isModel);
        }
        @Override public void draw() {}
        @Override public void draw(RenderLayer layer) {}
    }

    private static final class CaptureStream implements VertexConsumer {
        private final Vec3 origin;
        private final PlayerEspModule esp;
        private final int color;
        private final VisualRenderer output;
        private final boolean modelLayer;
        private final Vec3[] corners = new Vec3[4];
        private int count;

        private CaptureStream(Vec3 origin, PlayerEspModule esp, int color, VisualRenderer output, boolean modelLayer) {
            this.origin = origin;
            this.esp = esp;
            this.color = color;
            this.output = output;
            this.modelLayer = modelLayer;
        }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            if (!modelLayer) return this;
            corners[count++] = origin.add(x, y, z);
            if (count == 4) {
                if (esp.shapeMode != PlayerEspModule.ShapeMode.LINES) {
                    output.modelQuad(corners, color, esp.fillOpacity, esp.throughWalls);
                }
                if (esp.shapeMode != PlayerEspModule.ShapeMode.SIDES) {
                    for (int i = 0; i < 4; i++) {
                        output.lineDepth(corners[i], corners[(i + 1) % 4], esp.lineWidth * .018f,
                                color, 1f, esp.throughWalls);
                    }
                }
                count = 0;
            }
            return this;
        }

        @Override public VertexConsumer color(int argb) { return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public VertexConsumer lineWidth(float width) { return this; }
    }
}

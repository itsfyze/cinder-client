package dev.cinder.fabric.effects;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cinder.visuals.BackAccessoriesModule;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public final class BackAccessoriesFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final RenderLayer MESH = RenderLayer.of("cinder_accessories",
            RenderSetup.builder(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("cinder", "pipeline/accessories"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withBlend(BlendFunction.TRANSLUCENT).withCull(false).withDepthWrite(false)
                    .build()).translucent().build());

    private static final int EDGE = 0x987AF8;
    private static final int FACE = 0x553BB3;
    private static final int TIP = 0xC3E8FF;
    private static final float[][] WING_POINTS = {
            {.09f, .05f, .17f}, {.40f, -.22f, .24f}, {.73f, -.38f, .34f},
            {.61f, .04f, .37f}, {.89f, -.10f, .46f}, {.61f, .31f, .42f},
            {.37f, .49f, .31f}, {.30f, .29f, .22f}
    };
    private static final int[][] WING_FACES = {{0,1,3}, {1,2,3}, {0,3,7}, {3,4,5}, {3,5,7}, {5,6,7}};

    private BackAccessoriesFeature(PlayerEntityRenderer<?> renderer) {
        super(renderer);
    }

    public static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, factory, context) -> {
            if (renderer instanceof PlayerEntityRenderer<?> player) factory.register(new BackAccessoriesFeature(player));
        });
    }

    public static boolean replaceElytra(PlayerEntityRenderState state) {
        var module = settings(state);
        return module != null && module.replaceElytra && module.opacity > 0f && module.size > 0f;
    }

    private static BackAccessoriesModule settings(PlayerEntityRenderState state) {
        var local = MinecraftClient.getInstance().player;
        return local != null && state.id == local.getId() && !state.invisible && !state.spectator
                ? FabricVisualRuntime.backAccessories() : null;
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                       float limbAngle, float limbDistance) {
        var module = settings(state);
        if (module == null || module.opacity <= 0f || module.size <= 0f) return;
        int opacity = Math.round(Math.clamp(module.opacity, 0f, 1f) * 255);
        float size = Math.clamp(module.size, .15f, 3f);
        float glow = Math.clamp(module.glow, 0f, 2f);
        float oscillation = (float) Math.sin(state.age * .14f) * .13f * module.motion;
        boolean wings = module.mode == BackAccessoriesModule.Mode.SHARD_WINGS;

        matrices.push();
        getContextModel().body.applyTransform(matrices);
        matrices.scale(size, size, size);
        for (int side = -1; side <= 1; side += 2) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(side * oscillation));
            final int direction = side;
            queue.submitCustom(matrices, MESH, (entry, buffer) -> wing(entry, buffer, direction, wings, opacity, glow));
            matrices.pop();
        }
        matrices.pop();

        if (module.head == BackAccessoriesModule.Head.CROWN || module.oniMask) {
            matrices.push();
            getContextModel().head.applyTransform(matrices);
            boolean crown = module.head == BackAccessoriesModule.Head.CROWN;
            boolean mask = module.oniMask;
            queue.submitCustom(matrices, MESH, (entry, buffer) -> {
                if (crown) crown(entry, buffer, opacity, glow);
                if (mask) mask(entry, buffer, opacity);
            });
            matrices.pop();
        }
    }

    private static void wing(MatrixStack.Entry entry, VertexConsumer buffer, int side, boolean wings, int alpha, float glow) {
        float width = wings ? 1f : .56f;
        for (int i = 0; i < WING_FACES.length; i++) {
            int[] triangle = WING_FACES[i];
            for (int index : triangle) {
                float[] point = WING_POINTS[index];
                int rgb = index == 2 || index == 4 ? TIP : i % 2 == 0 ? FACE : EDGE;
                vertex(entry, buffer, point[0] * side * width, point[1], point[2], rgb, alpha, glow);
            }
            float[] last = WING_POINTS[triangle[2]];
            int rgb = triangle[2] == 2 || triangle[2] == 4 ? TIP : i % 2 == 0 ? FACE : EDGE;
            vertex(entry, buffer, last[0] * side * width, last[1], last[2], rgb, alpha, glow);
        }
    }

    private static void crown(MatrixStack.Entry entry, VertexConsumer buffer, int alpha, float glow) {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            double b = Math.PI * (i + 1) / 4;
            double tip = (a + b) / 2;
            vertex(entry, buffer, (float) Math.cos(a) * .33f, -.53f, (float) Math.sin(a) * .33f, FACE, alpha, glow);
            vertex(entry, buffer, (float) Math.cos(b) * .33f, -.53f, (float) Math.sin(b) * .33f, FACE, alpha, glow);
            vertex(entry, buffer, (float) Math.cos(tip) * .35f, -.72f, (float) Math.sin(tip) * .35f, TIP, alpha, glow);
            vertex(entry, buffer, (float) Math.cos(tip) * .35f, -.72f, (float) Math.sin(tip) * .35f, TIP, alpha, glow);
        }
    }

    private static void mask(MatrixStack.Entry entry, VertexConsumer buffer, int alpha) {
        for (int side = -1; side <= 1; side += 2) {
            vertex(entry, buffer, 0, -.13f, -.35f, 0x782847, alpha, 1);
            vertex(entry, buffer, side * .25f, -.23f, -.34f, 0xBC5269, alpha, 1);
            vertex(entry, buffer, side * .21f, -.015f, -.34f, 0x84234A, alpha, 1);
            vertex(entry, buffer, 0, .06f, -.35f, 0x5D2440, alpha, 1);
        }
    }

    private static void vertex(MatrixStack.Entry entry, VertexConsumer buffer, float x, float y, float z,
                               int rgb, int alpha, float glow) {
        float brightness = .67f + glow * .33f;
        int red = Math.min(255, Math.round((rgb >> 16 & 255) * brightness));
        int green = Math.min(255, Math.round((rgb >> 8 & 255) * brightness));
        int blue = Math.min(255, Math.round((rgb & 255) * brightness));
        buffer.vertex(entry, x, y, z).color(red, green, blue, alpha);
    }
}

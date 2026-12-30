package dev.cinder.fabric.effects;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cinder.visuals.FireModule;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.model.ModelBaker;
import net.minecraft.client.texture.AtlasManager;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

public final class CustomFireOverlay {
    private static final Identifier SHADER = Identifier.of("cinder", "core/custom_fire");
    private static final RenderPipeline OVERLAY = pipeline("custom_fire", DepthTestFunction.NO_DEPTH_TEST);
    private static final RenderPipeline WORLD = pipeline("custom_fire_entity", DepthTestFunction.LEQUAL_DEPTH_TEST);
    private static final Map<Identifier, RenderLayer> LAYERS = new HashMap<>();
    private static final Map<Identifier, RenderLayer> WORLD_LAYERS = new HashMap<>();

    private CustomFireOverlay() {}

    public static boolean draw(MatrixStack matrices, VertexConsumerProvider buffers, Sprite sprite) {
        FireModule fire = FabricVisualRuntime.customFire();
        if (fire == null) return false;

        float alpha = FabricVisualRuntime.fireOpacity(fire.opacity) * ((fire.customColor >>> 24) / 255f);
        if (alpha <= 0) return true;
        float height = .35f + Math.clamp(fire.height, 0f, 1.6f) * .90f;
        float lower = -.52f + height * .30f;
        VertexConsumer vertices = buffers.getBuffer(LAYERS.computeIfAbsent(sprite.getAtlasId(), id -> layer(id, OVERLAY)));
        for (int side = -1; side <= 1; side += 2) {
            matrices.push();
            try {
                matrices.translate(side * .24f, FabricVisualRuntime.lowerFire(lower), 0f);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-side * 10f));
                quad(vertices, matrices.peek().getPositionMatrix(), sprite, .5f, -height / 2f, height / 2f, -.5f, alpha);
            } finally {
                matrices.pop();
            }
        }
        return true;
    }

    public static boolean drawEntity(MatrixStack.Entry entry, VertexConsumerProvider buffers, EntityRenderState entity,
                                     Quaternionf rotation, AtlasManager atlases) {
        FireModule fire = FabricVisualRuntime.customFire();
        if (fire == null || entity.squaredDistanceToCamera > (double) fire.range * fire.range || entity.width <= 0f) return false;
        float alpha = Math.clamp(fire.opacity, 0f, 1f) * ((fire.customColor >>> 24) / 255f);
        if (alpha <= 0f) return true;
        Sprite first = atlases.getSprite(ModelBaker.FIRE_0);
        Sprite second = atlases.getSprite(ModelBaker.FIRE_1);
        var layer = WORLD_LAYERS.computeIfAbsent(first.getAtlasId(), id -> layer(id, WORLD));
        VertexConsumer vertices = buffers.getBuffer(layer);
        var model = new Matrix4f(entry.getPositionMatrix()).rotate(rotation);
        float width = entity.width * .73f;
        float height = Math.max(entity.height, entity.width) * (.62f + Math.clamp(fire.height, 0f, 1.6f) * .62f);
        float step = width * .67f;
        int count = Math.clamp((int) Math.ceil(height / step), 1, 16);
        for (int i = 0; i < count; i++) {
            float bottom = i * step;
            quad(vertices, model, i % 2 == 0 ? first : second, width, bottom, bottom + step * 2.0f,
                    entity.width * .61f + .018f * i, alpha);
            width *= .88f;
        }
        return true;
    }

    private static void quad(VertexConsumer buffer, Matrix4fc matrix, Sprite sprite, float width,
                             float bottom, float top, float z, float alpha) {
        buffer.vertex(matrix, -width, bottom, z).texture(sprite.getMaxU(), sprite.getMaxV()).color(0f, 0f, 0f, alpha);
        buffer.vertex(matrix, width, bottom, z).texture(sprite.getMinU(), sprite.getMaxV()).color(1f, 0f, 0f, alpha);
        buffer.vertex(matrix, width, top, z).texture(sprite.getMinU(), sprite.getMinV()).color(1f, 1f, 0f, alpha);
        buffer.vertex(matrix, -width, top, z).texture(sprite.getMaxU(), sprite.getMinV()).color(0f, 1f, 0f, alpha);
    }

    private static RenderPipeline pipeline(String id, DepthTestFunction depth) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("cinder", "pipeline/" + id))
                .withVertexShader(SHADER).withFragmentShader(SHADER).withSampler("Sampler0")
                .withDepthTestFunction(depth).withDepthWrite(false).withCull(false).withBlend(BlendFunction.TRANSLUCENT)
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS).build();
    }

    private static RenderLayer layer(Identifier atlas, RenderPipeline pipeline) {
        return RenderLayer.of(pipeline.getLocation().getPath(), RenderSetup.builder(pipeline).texture("Sampler0", atlas)
                .textureTransform(new TextureTransform("cinder_fire_settings", CustomFireOverlay::settings))
                .build());
    }

    private static Matrix4f settings() {
        var fire = FabricVisualRuntime.customFire();
        if (fire == null) return new Matrix4f();
        int tint = fire.customColor;
        float time = (System.nanoTime() / 1_000_000L % 600_000L) / 1000f * fire.speed;
        return new Matrix4f()
                .m00((tint >> 16 & 255) / 255f).m01((tint >> 8 & 255) / 255f).m02((tint & 255) / 255f)
                .m10(time).m11(fire.glow).m12(fire.embers).m13(fire.heatShimmer)
                .m20(fire.mode == FireModule.Mode.INFERNO ? 1 : 0).m21(2 - fire.quality.ordinal());
    }
}

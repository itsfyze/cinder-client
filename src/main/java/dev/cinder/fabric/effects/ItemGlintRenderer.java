package dev.cinder.fabric.effects;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cinder.visuals.EnchantmentShaderModule;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.OutputTarget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public final class ItemGlintRenderer {
    private static final Identifier SHADER = Identifier.of("cinder", "core/item_glint");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(
                    RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET,
                    RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.of("cinder", "pipeline/item_glint"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withSampler("Sampler0").withDepthWrite(false).withCull(false)
            .withDepthTestFunction(DepthTestFunction.EQUAL_DEPTH_TEST).withBlend(BlendFunction.GLINT)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE, VertexFormat.DrawMode.QUADS).build();
    private static final RenderLayer GUI = layer("item_glint", OutputTarget.MAIN_TARGET, 8f);
    private static final RenderLayer ENTITY = layer("item_glint_entity", OutputTarget.MAIN_TARGET, .5f);
    private static final RenderLayer TRANSLUCENT = layer("item_glint_translucent", OutputTarget.ITEM_ENTITY_TARGET, 8f);

    private static final RenderLayer ARMOR = RenderLayer.of("cinder_armor_glint", RenderSetup.builder(PIPELINE)
            .texture("Sampler0", ItemRenderer.ENTITY_ENCHANTMENT_GLINT)
            .textureTransform(new TextureTransform("armor_glint", () -> transform(.16f)))
            .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).build());

    private ItemGlintRenderer() {}

    public static RenderLayer replacement(RenderLayer original) {
        if (original.getRenderPipeline() != RenderPipelines.GLINT || FabricVisualRuntime.itemEnchants() == null) return null;
        if (original == RenderLayers.armorEntityGlint()) return ARMOR;
        if (original == RenderLayers.glint()) return GUI;
        if (original == RenderLayers.entityGlint()) return ENTITY;
        return original == RenderLayers.glintTranslucent() ? TRANSLUCENT : null;
    }

    private static RenderLayer layer(String name, OutputTarget target, float textureScale) {
        return RenderLayer.of("cinder_" + name, RenderSetup.builder(PIPELINE)
                .texture("Sampler0", ItemRenderer.ITEM_ENCHANTMENT_GLINT)
                .textureTransform(new TextureTransform(name, () -> transform(textureScale)))
                .outputTarget(target).build());
    }

    private static Matrix4f transform(float textureScale) {
        var settings = FabricVisualRuntime.itemEnchants();
        if (settings == null) return new Matrix4f();

        double time = (System.nanoTime() / 1_000_000L % 1_000_000L) / 1000d * settings.speed;
        float width = textureScale / Math.max(.15f, settings.scale);
        int color = settings.customColor;
        // The glint shader reads tint and mode from the matrix's unused Z column.
        return new Matrix4f().translation((float) (time * .29 % 1), (float) (time * .53 % 1), 0)
                .rotateZ(.18f).scale(width, width, 1f)
                .m02(settings.mode == EnchantmentShaderModule.Mode.PLASMA ? 1f : 0f)
                .m20((color >> 16 & 255) / 255f).m21((color >> 8 & 255) / 255f)
                .m22((color & 255) / 255f).m23((color >>> 24) / 255f * settings.intensity);
    }
}

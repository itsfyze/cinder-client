package dev.cinder.fabric.effects;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cinder.visuals.HandShaderModule;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

final class HandShaderComposite {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("cinder", "pipeline/hand_outline"))
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .withVertexShader(Identifier.of("cinder", "core/esp_outline"))
            .withFragmentShader(Identifier.of("cinder", "core/hand_outline"))
            .withSampler("CurrentMask").withSampler("SwingMask")
            .withUniform("PostData", UniformType.UNIFORM_BUFFER).withUniform("HandData", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT).withCull(false).build();

    private static final DynamicUniformStorage<HandData> UNIFORMS = new DynamicUniformStorage<>("Cinder hand settings", 32, 16);

    private record HandData(HandShaderModule settings, float trail) implements DynamicUniformStorage.Uploadable {
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer)
                    .putVec4(Math.clamp(settings.lineWidth, .2f, 9f), Math.clamp(settings.radius, 1, 40),
                            Math.clamp(settings.glow, 0f, 2f), Math.clamp(settings.brightness, 0f, 2f))
                    .putVec4(Math.clamp(settings.fill, 0f, 1f) * Math.clamp(settings.materialStrength, 0f, 2f),
                            Math.clamp(settings.textureDetail, 0f, 1f), Math.clamp(trail, 0f, 1f),
                            Math.clamp(settings.trailWidth, .2f, 8f));
        }
    }

    private HandShaderComposite() {}

    static void draw(Framebuffer mask, Framebuffer trail, Framebuffer output, HandShaderModule settings, float trailOpacity) {
        UNIFORMS.clear();
        var data = UNIFORMS.write(new HandData(settings, trailOpacity));
        var sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        var quad = EspShaderComposite.prepareQuad(mask.textureWidth, mask.textureHeight);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Cinder hand effect", output.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("HandData", data);
            pass.bindTexture("CurrentMask", mask.getColorAttachmentView(), sampler);
            pass.bindTexture("SwingMask", trail.getColorAttachmentView(), sampler);
            quad.draw(pass);
        }
    }
}

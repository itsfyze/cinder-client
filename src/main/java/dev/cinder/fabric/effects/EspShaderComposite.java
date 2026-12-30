/* Fullscreen post-process adapted from Meteor Client PostProcessShader and MeshRenderer.
 * Copyright (c) Meteor Development. GPL-3.0.
 * Commit 48030717dc0d4898a195a713fb048bf597fc5b54.
 */
package dev.cinder.fabric.effects;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class EspShaderComposite {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withLocation(Identifier.of("cinder", "pipeline/esp_outline"))
        .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(Identifier.of("cinder", "core/esp_outline"))
        .withFragmentShader(Identifier.of("cinder", "core/esp_outline"))
        .withSampler("u_Texture")
        .withUniform("PostData", UniformType.UNIFORM_BUFFER)
        .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false).withBlend(BlendFunction.TRANSLUCENT).withCull(false).build();
    private static final DynamicUniformStorage<PostData> POST = new DynamicUniformStorage<>(
        "Cinder ESP post", new Std140SizeCalculator().putVec2().putFloat().get(), 16);
    private record PostData(float width, float height) implements DynamicUniformStorage.Uploadable {
        public void write(ByteBuffer buffer) { Std140Builder.intoBuffer(buffer).putVec2(width, height).putFloat(0); }
    }
    private static final ByteBuffer VERTICES = BufferUtils.createByteBuffer(4 * 3 * Float.BYTES);
    private static final ByteBuffer INDICES = BufferUtils.createByteBuffer(6 * Integer.BYTES);
    static {
        VERTICES.asFloatBuffer().put(new float[]{-1,-1,0, -1,1,0, 1,1,0, 1,-1,0});
        INDICES.asIntBuffer().put(new int[]{0,1,2,0,2,3});
    }
    private EspShaderComposite() {}
    public static void draw(Framebuffer mask, Framebuffer output, int width, float opacity, int shape, float glow) {
        if (mask == output) throw new IllegalArgumentException("Mask and output must differ");
        var quad = prepareQuad(mask.textureWidth, mask.textureHeight);
        EspOutlineUniforms.flipFrame();
        var outline = EspOutlineUniforms.write(width, opacity, shape, glow);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var pass = encoder.createRenderPass(() -> "Cinder ESP composite", output.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("OutlineData", outline);
            pass.bindTexture("u_Texture", mask.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            quad.draw(pass);
        }
    }

    static ScreenQuad prepareQuad(int width, int height) {
        VERTICES.rewind();
        INDICES.rewind();
        var vb = VertexFormats.POSITION.uploadImmediateVertexBuffer(VERTICES);
        var ib = VertexFormats.POSITION.uploadImmediateIndexBuffer(INDICES);
        POST.clear();
        return new ScreenQuad(vb, ib, POST.write(new PostData(width, height)));
    }

    record ScreenQuad(GpuBuffer vertices, GpuBuffer indices, GpuBufferSlice post) {
        void draw(RenderPass pass) {
            pass.setUniform("PostData", post);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices, VertexFormat.IndexType.INT);
            pass.drawIndexed(0, 0, 6, 1);
        }
    }
}

package dev.cinder.fabric.effects;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cinder.visuals.AmbienceModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class AuroraSkyRenderer {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("cinder", "pipeline/aurora"))
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .withVertexShader(Identifier.of("cinder", "core/esp_outline"))
            .withFragmentShader(Identifier.of("cinder", "core/aurora"))
            .withUniform("PostData", UniformType.UNIFORM_BUFFER)
            .withUniform("AuroraData", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT).withCull(false).build();
    private static final DynamicUniformStorage<AuroraData> UNIFORMS = new DynamicUniformStorage<>("Cinder sky settings", 48, 16);

    private record AuroraData(Vector4f view, Vector4f weather, Vector4f style) implements DynamicUniformStorage.Uploadable {
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer).putVec4(view).putVec4(weather).putVec4(style);
        }
    }

    private AuroraSkyRenderer() {}

    public static void draw() {
        var module = FabricVisualRuntime.ambience();
        if (module == null || !module.sky || module.skyMode != AmbienceModule.SkyMode.AURORA || module.skyIntensity <= 0) return;
        var client = MinecraftClient.getInstance();
        var output = client.getFramebuffer();
        var camera = client.gameRenderer.getCamera();
        float radians = (float) Math.PI / 180f;
        var view = new Vector4f(camera.getYaw() * radians, camera.getPitch() * radians,
                output.textureWidth / (float) output.textureHeight,
                (float) Math.tan(client.options.getFov().getValue() * radians / 2f));
        float time = (System.nanoTime() / 1_000_000L % 1_000_000L) / 1000f;
        float rain = client.world == null ? 0 : client.world.getRainGradient(1f);
        var weather = new Vector4f(time * module.skySpeed * .14f, module.skyIntensity, module.skySoftness, rain);
        var style = new Vector4f(module.stars, module.auroraColors == AmbienceModule.ColorMode.THEME ? 0f : 1f,
                module.skyQuality.equalsIgnoreCase("High") ? 2f : module.skyQuality.equalsIgnoreCase("Low") ? 0f : 1f,
                module.coverHorizonBand ? 1f : 0f);

        UNIFORMS.clear();
        var settings = UNIFORMS.write(new AuroraData(view, weather, style));
        var quad = EspShaderComposite.prepareQuad(output.textureWidth, output.textureHeight);
        var color = RenderSystem.outputColorTextureOverride;
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Cinder aurora",
                color == null ? output.getColorAttachmentView() : color, OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("AuroraData", settings);
            quad.draw(pass);
        }
    }
}

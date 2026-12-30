package dev.cinder.fabric.effects;

import dev.cinder.fabric.ui.CinderTheme;
import dev.cinder.visuals.BlockEffectsModule;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.util.math.BlockPos;

final class TargetBlockOutline {
    private BlockPos lastBlock;
    private long entered;
    private Object lastWorld;

    boolean draw(WorldRenderContext context, OutlineRenderState state, BlockEffectsModule module) {
        var world = MinecraftClient.getInstance().world;
        if (!module.enabled() || !module.blockOutline || state.shape().isEmpty()) {
            clear();
            return true;
        }
        long now = System.nanoTime();
        if (world != lastWorld || !state.pos().equals(lastBlock)) {
            lastBlock = state.pos();
            lastWorld = world;
            entered = now;
        }
        float fade = module.smoothTransition ? Math.clamp((now - entered) / 120_000_000f, 0.15f, 1f) : 1f;
        int rgb = module.useThemeColor ? CinderTheme.rgb() : module.outlineColor;
        var camera = context.worldState().cameraRenderState.pos;
        double x = state.pos().getX() - camera.x;
        double y = state.pos().getY() - camera.y;
        double z = state.pos().getZ() - camera.z;
        if (module.fillEnabled && module.fillOpacity > 0) {
            var fill = context.consumers().getBuffer(RenderLayers.debugQuads());
            var matrix = context.matrices().peek().getPositionMatrix();
            int color = argb(rgb, module.fillOpacity * fade);
            state.shape().forEachBox((minX, minY, minZ, maxX, maxY, maxZ) -> {
                float a = (float) (x + minX - 0.001), b = (float) (y + minY - 0.001), c = (float) (z + minZ - 0.001);
                float d = (float) (x + maxX + 0.001), e = (float) (y + maxY + 0.001), f = (float) (z + maxZ + 0.001);
                quad(fill, matrix, color, a,b,c, a,e,c, d,e,c, d,b,c);
                quad(fill, matrix, color, a,b,f, d,b,f, d,e,f, a,e,f);
                quad(fill, matrix, color, a,b,c, a,b,f, a,e,f, a,e,c);
                quad(fill, matrix, color, d,b,c, d,e,c, d,e,f, d,b,f);
                quad(fill, matrix, color, a,e,c, a,e,f, d,e,f, d,e,c);
                quad(fill, matrix, color, a,b,c, d,b,c, d,b,f, a,b,f);
            });
        }
        if (module.outlineOpacity > 0) {
            VertexRendering.drawOutline(context.matrices(), context.consumers().getBuffer(RenderLayers.linesTranslucent()),
                    state.shape(), x, y, z, argb(rgb, module.outlineOpacity * fade), module.outlineWidth);
        }
        return false;
    }

    void clear() { lastBlock = null; lastWorld = null; }

    private static int argb(int rgb, float alpha) { return rgb | Math.round(255 * alpha) << 24; }

    private static void quad(VertexConsumer out, org.joml.Matrix4f matrix, int color,
            float x1, float y1, float z1, float x2, float y2, float z2,
            float x3, float y3, float z3, float x4, float y4, float z4) {
        out.vertex(matrix, x1, y1, z1).color(color);
        out.vertex(matrix, x2, y2, z2).color(color);
        out.vertex(matrix, x3, y3, z3).color(color);
        out.vertex(matrix, x4, y4, z4).color(color);
    }
}

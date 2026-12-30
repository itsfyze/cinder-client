package dev.cinder.fabric.effects;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cinder.visuals.AmbienceModule;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

final class WaterShoreFoam {
    private static final int RADIUS = 14;
    private static final int MAX_EDGES = 512;
    private static final RenderLayer LAYER = RenderLayer.of("cinder_water_shore_foam",
            RenderSetup.builder(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("cinder", "pipeline/water_shore_foam"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).withBlend(BlendFunction.TRANSLUCENT)
                    .build()).translucent().build());

    private record Edge(int x, float y, int z, int dx, int dz) {}

    private final List<Edge> edges = new ArrayList<>();
    private final BlockPos.Mutable cell = new BlockPos.Mutable();
    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private final VertexConsumerProvider.Immediate buffers = VertexConsumerProvider.immediate(new BufferAllocator(4096));
    private ClientWorld world;
    private int ticksUntilScan;

    void tick(ClientWorld next, BlockPos center, AmbienceModule settings) {
        if (next != world) {
            edges.clear();
            world = next;
            ticksUntilScan = 0;
        }
        if (next == null || center == null || strength(settings) <= 0f) {
            edges.clear();
            ticksUntilScan = 0;
            return;
        }
        if (ticksUntilScan-- > 0) return;
        ticksUntilScan = 5;
        edges.clear();
        int lowY = Math.max(next.getBottomY(), center.getY() - 10);
        int highY = Math.min(next.getTopYInclusive(), center.getY() + 4);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (x * x + z * z > RADIUS * RADIUS) continue;
                int px = center.getX() + x;
                int pz = center.getZ() + z;
                if (!next.getChunkManager().isChunkLoaded(px >> 4, pz >> 4)) continue;
                for (int y = lowY; y <= highY; y++) {
                    addEdges(next, px, y, pz);
                    if (edges.size() >= MAX_EDGES) return;
                }
            }
        }
    }

    private void addEdges(ClientWorld world, int x, int y, int z) {
        var block = world.getBlockState(cell.set(x, y, z));
        if (!block.isOf(Blocks.WATER) || !block.getFluidState().isStill() ||
                !world.getBlockState(probe.set(x, y + 1, z)).isAir()) return;
        float height = y + block.getFluidState().getHeight() + 0.003f;
        for (Direction direction : Direction.Type.HORIZONTAL) {
            int dx = direction.getOffsetX();
            int dz = direction.getOffsetZ();
            if (solid(world, x + dx, y, z + dz) &&
                    flatCorner(world, x, y, z, dz, -dx, dx, dz) &&
                    flatCorner(world, x, y, z, -dz, dx, dx, dz) &&
                    edges.size() < MAX_EDGES) {
                edges.add(new Edge(x, height, z, dx, dz));
            }
        }
    }

    private boolean flatCorner(ClientWorld world, int x, int y, int z, int sideX, int sideZ, int bankX, int bankZ) {
        return flatNeighbor(world, x + sideX, y, z + sideZ) &&
                flatNeighbor(world, x + sideX + bankX, y, z + sideZ + bankZ);
    }

    private boolean flatNeighbor(ClientWorld world, int x, int y, int z) {
        if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) return false;
        var block = world.getBlockState(probe.set(x, y, z));
        if (block.isOpaqueFullCube()) return true;
        return block.isOf(Blocks.WATER) && block.getFluidState().isStill() &&
                world.getBlockState(probe.set(x, y + 1, z)).isAir();
    }

    private boolean solid(ClientWorld world, int x, int y, int z) {
        return world.getChunkManager().isChunkLoaded(x >> 4, z >> 4) &&
                world.getBlockState(probe.set(x, y, z)).isOpaqueFullCube();
    }

    private static float strength(AmbienceModule settings) {
        return settings != null && settings.water ? Math.clamp(settings.waterFoam, 0f, 2f) * 0.5f : 0f;
    }

    int draw(MatrixStack.Entry matrix, Vec3d eye, double ticks, AmbienceModule settings) {
        float strength = strength(settings);
        if (strength <= 0f || edges.isEmpty()) return 0;
        VertexConsumer consumer = null;
        int drawn = 0;
        for (Edge edge : edges) {
            double distanceSq = eye.squaredDistanceTo(edge.x + .5, edge.y, edge.z + .5);
            if (eye.y <= edge.y || distanceSq >= RADIUS * RADIUS) continue;
            float fade = (float) Math.clamp((RADIUS - Math.sqrt(distanceSq)) / 4, 0, 1);
            if (consumer == null) consumer = buffers.getBuffer(LAYER);
            drawEdge(consumer, matrix, eye, edge, ticks, strength * fade);
            drawn++;
        }
        if (consumer != null) buffers.draw(LAYER);
        return drawn;
    }

    private static void drawEdge(VertexConsumer out, MatrixStack.Entry matrix, Vec3d eye,
                                 Edge edge, double ticks, float strength) {
        float x = (float) (edge.x + .5 + edge.dx * .499 - eye.x);
        float y = (float) (edge.y - eye.y);
        float z = (float) (edge.z + .5 + edge.dz * .499 - eye.z);
        int alongX = -edge.dz;
        int alongZ = edge.dx;
        float previousWidth = 0f;
        int previousColor = 0;
        for (int i = 0; i <= 4; i++) {
            float along = i * .25f - .5f;
            double phase = x + eye.x + alongX * along + (z + eye.z + alongZ * along) * .73;
            float pulse = (float) Math.sin(phase * 5.6 - ticks * .16);
            float width = (.074f + .065f * strength) * (1f + .42f * pulse);
            int color = Math.round(strength * (146 + 61 * pulse)) << 24 | 0xeafaff;
            if (i != 0) {
                float px = x + alongX * (along - .25f);
                float pz = z + alongZ * (along - .25f);
                float nx = x + alongX * along;
                float nz = z + alongZ * along;
                out.vertex(matrix, px, y, pz).color(previousColor);
                out.vertex(matrix, nx, y, nz).color(color);
                out.vertex(matrix, nx - edge.dx * width, y, nz - edge.dz * width).color(0xeafaff);
                out.vertex(matrix, px - edge.dx * previousWidth, y, pz - edge.dz * previousWidth).color(0xeafaff);
            }
            previousWidth = width;
            previousColor = color;
        }
    }
}

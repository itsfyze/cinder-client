package dev.cinder.fabric.effects;

import dev.cinder.visuals.EffectMath;
import dev.cinder.visuals.VisualContext.Vec3;
import dev.cinder.visuals.VisualRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayDeque;
import java.util.Deque;
import org.joml.Vector3f;

final class WorldEffectsRenderer implements VisualRenderer {
    private static final com.mojang.blaze3d.pipeline.RenderPipeline XRAY_PIPELINE = com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.gl.RenderPipelines.RENDERTYPE_LINES_SNIPPET)
            .withLocation(net.minecraft.util.Identifier.of("cinder", "pipeline/xray_lines"))
            .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT)
            .build();
    private static final net.minecraft.client.render.RenderLayer XRAY_LINES = net.minecraft.client.render.RenderLayer.of("cinder_xray_lines", net.minecraft.client.render.RenderSetup.builder(XRAY_PIPELINE).translucent().build());
    private static net.minecraft.client.render.RenderLayer createBoxLayer(boolean xray) {
        var pipeline = com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.gl.RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(net.minecraft.util.Identifier.of("cinder", xray ? "pipeline/box_xray" : "pipeline/box_depth"))
            .withVertexFormat(net.minecraft.client.render.VertexFormats.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.DrawMode.QUADS)
            .withDepthTestFunction(xray ? com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST : com.mojang.blaze3d.platform.DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT).build();
        return net.minecraft.client.render.RenderLayer.of(xray ? "cinder_box_xray" : "cinder_box_depth", net.minecraft.client.render.RenderSetup.builder(pipeline).translucent().build());
    }
    private static final net.minecraft.client.render.RenderLayer BOX_XRAY = createBoxLayer(true), BOX_DEPTH = createBoxLayer(false);
    private static final int MAX_PARTICLES = 512;
    private static final int MAX_RINGS = 48;
    private static final int MAX_LINES = 8192;
    private final Deque<Particle> particles = new ArrayDeque<>();
    private final Deque<Ring> rings = new ArrayDeque<>();
    net.minecraft.client.render.Frustum frustum;
    private int ringSegments = 40;
    private WorldRenderContext frame;
    private Vec3 camera;
    private final Vector3f transformed = new Vector3f();
    private long now;
    private String owner;
    private int lines;
    private int labels;

    private record Particle(String owner, Vec3 point, Vec3 velocity, int color, float size, long start, int life) {}
    private record Ring(String owner, Vec3 center, float radius, float width, int color, float alpha, long start) {}

    void time(long now) {
        this.now = now;
        particles.removeIf(particle -> now - particle.start >= particle.life);
        rings.removeIf(ring -> now - ring.start >= 450);
    }

    void beginFrame(WorldRenderContext frame, Vec3 camera) {
        this.frame = frame;
        this.camera = camera;
        var optimizer = FabricVisualRuntime.fpsOptimizer();
        if (optimizer == null || !optimizer.culling()) frustum = null;
        ringSegments = optimizer != null && optimizer.optimizing() && optimizer.optimizeEffects ? 20 : 40;
        lines = 0;
        labels = 0;
    }

    void endFrame() {
        frame = null;
        camera = null;
    }

    int lineCount() { return lines; }
    int labelCount() { return labels; }

    @Override
    public void beginModule(String id) {
        owner = id;
    }

    @Override
    public void particle(Vec3 point, Vec3 velocity, int argb, float size, int lifeMs) {
        // Frame-driven dots already represent persistent samples; draw them once per frame.
        if (frame != null) {
            cross(point, argb, size, 1f);
            return;
        }
        if (particles.size() == MAX_PARTICLES) particles.removeFirst();
        particles.addLast(new Particle(owner, point, velocity, argb, size, now, Math.clamp(lifeMs, 50, 8000)));
    }

    @Override
    public void ring(Vec3 point, float radius, float thickness, int argb, float alpha) {
        if (frame != null) {
            EffectMath.circle(this, point, radius, ringSegments, thickness, argb, alpha);
            return;
        }
        if (rings.size() == MAX_RINGS) rings.removeFirst();
        rings.addLast(new Ring(owner, point, radius, thickness, argb, alpha, now));
    }

    void drawTransient() {
        for (Particle particle : particles) {
            float progress = Math.clamp((now - particle.start) / (float) particle.life, 0f, 1f);
            Vec3 center = particle.point.add(particle.velocity.mul((now - particle.start) / 50.0));
            cross(center, particle.color, particle.size, 1f - progress);
        }
        for (Ring ring : rings) {
            float progress = Math.clamp((now - ring.start) / 450f, 0f, 1f);
            EffectMath.circle(this, ring.center, ring.radius * (0.25f + 0.75f * progress), ringSegments,
                    ring.width, ring.color, ring.alpha * (1f - progress));
        }
    }

    private void cross(Vec3 p, int color, float size, float alpha) {
        double radius = Math.clamp(size * 0.16, 0.015, 0.5);
        if (!visible(p.add(-radius, -radius, -radius), p.add(radius, radius, radius))) return;
        line(p.add(-radius, 0, 0), p.add(radius, 0, 0), 0.025f, color, alpha);
        line(p.add(0, -radius, 0), p.add(0, radius, 0), 0.025f, color, alpha);
        line(p.add(0, 0, -radius), p.add(0, 0, radius), 0.025f, color, alpha);
    }

    @Override
    public void line(Vec3 a, Vec3 b, float width, int color, float alpha) {
        lineDepth(a, b, width, color, alpha, false);
    }

    @Override
    public void lineDepth(Vec3 a, Vec3 b, float width, int color, float alpha, boolean throughWalls) {
        if (frame == null || lines >= MAX_LINES || a.distanceSq(camera) > 224 * 224) return;
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!Double.isFinite(length) || length < 0.00001) return;
        int opacity = Math.round((color >>> 24) * Math.clamp(alpha, 0f, 1f));
        if (opacity == 0) return;
        int argb = (color & 0xFFFFFF) | (opacity << 24);
        VertexConsumer buffer = frame.consumers().getBuffer(throughWalls ? XRAY_LINES : RenderLayers.linesTranslucent());
        MatrixStack.Entry matrix = frame.matrices().peek();
        float px = Math.clamp(width * 60f, 1f, 9f);
        vertex(buffer, matrix, a, argb, (float) (dx / length), (float) (dy / length), (float) (dz / length), px);
        vertex(buffer, matrix, b, argb, (float) (dx / length), (float) (dy / length), (float) (dz / length), px);
        lines++;
    }

    private void vertex(VertexConsumer buffer, MatrixStack.Entry matrix, Vec3 p, int color,
                        float nx, float ny, float nz, float width) {
        position(buffer, matrix, (float) (p.x() - camera.x()), (float) (p.y() - camera.y()), (float) (p.z() - camera.z())).color(color);
        matrix.transformNormal(nx, ny, nz, transformed);
        buffer.normal(transformed.x, transformed.y, transformed.z).lineWidth(width);
    }

    @Override
    public void boxSides(Vec3 min, Vec3 max, int color, float alpha, boolean throughWalls) {
        if (!visible(min, max)) return;
        if (frame == null) return;
        int opacity = Math.round((color >>> 24) * Math.clamp(alpha,0f,1f));
        if (opacity == 0) return;
        int argb=(color & 0xffffff) | (opacity << 24);
        var buffer=frame.consumers().getBuffer(throughWalls ? BOX_XRAY : BOX_DEPTH);
        var matrix=frame.matrices().peek();
        float x0=(float)(min.x()-camera.x()), y0=(float)(min.y()-camera.y()), z0=(float)(min.z()-camera.z());
        float x1=(float)(max.x()-camera.x()), y1=(float)(max.y()-camera.y()), z1=(float)(max.z()-camera.z());
        face(buffer,matrix,argb,x0,y0,z0,x1,y0,z0,x1,y1,z0,x0,y1,z0);
        face(buffer,matrix,argb,x0,y0,z1,x0,y1,z1,x1,y1,z1,x1,y0,z1);
        face(buffer,matrix,argb,x0,y0,z0,x0,y1,z0,x0,y1,z1,x0,y0,z1);
        face(buffer,matrix,argb,x1,y0,z0,x1,y0,z1,x1,y1,z1,x1,y1,z0);
        face(buffer,matrix,argb,x0,y1,z0,x1,y1,z0,x1,y1,z1,x0,y1,z1);
        face(buffer,matrix,argb,x0,y0,z0,x0,y0,z1,x1,y0,z1,x1,y0,z0);
    }
    @Override
    public void modelQuad(Vec3[] corners, int color, float alpha, boolean throughWalls) {
        if (frame == null) return;
        int opacity = Math.round((color >>> 24) * Math.clamp(alpha, 0f, 1f));
        if (opacity == 0) return;
        int argb = (color & 0xFFFFFF) | (opacity << 24);
        var buffer = frame.consumers().getBuffer(throughWalls ? BOX_XRAY : BOX_DEPTH);
        var matrix = frame.matrices().peek();
        for (Vec3 point : corners) {
            position(buffer, matrix, (float)(point.x() - camera.x()), (float)(point.y() - camera.y()),
                    (float)(point.z() - camera.z())).color(argb);
        }
    }

    @Override
    public int blockQuads(int originX, int originZ, short[] positions, int[] colors, float alpha, boolean throughWalls) {
        if (frame == null || alpha <= 0 || colors.length == 0) return 0;
        var buffer = frame.consumers().getBuffer(throughWalls ? BOX_XRAY : BOX_DEPTH);
        var matrix = frame.matrices().peek();
        float scale = Math.min(alpha, 1f);
        double x = originX - camera.x();
        double z = originZ - camera.z();
        double y = -camera.y();
        int submitted = 0;
        for (int i = 0; i < colors.length; i++) {
            int opacity = Math.round((colors[i] >>> 24) * scale);
            if (opacity == 0) continue;
            int argb = (colors[i] & 0xFFFFFF) | (opacity << 24);
            for (int offset = i * 12, end = offset + 12; offset < end; offset += 3) {
                position(buffer, matrix, (float) (x + positions[offset]), (float) (y + positions[offset + 1]),
                        (float) (z + positions[offset + 2])).color(argb);
            }
            submitted++;
        }
        return submitted;
    }

    @Override
    public boolean inView(Vec3 lower, Vec3 upper) {
        return frame != null && visible(lower, upper);
    }

    @Override
    public void spawnerBeam(double x, double z, double bottom, double top, double radius, int argb,
                            float alpha, double pulse, boolean throughWalls) {
        if (frame == null || top <= bottom || !visible(new Vec3(x - radius * 6, bottom, z - radius * 6),
                new Vec3(x + radius * 6, top, z + radius * 6))) return;
        var buffer = frame.consumers().getBuffer(throughWalls ? BOX_XRAY : BOX_DEPTH);
        var matrix = frame.matrices().peek();
        float cx = (float)(x - camera.x()), cz = (float)(z - camera.z());
        float low = (float)(bottom - camera.y()), high = (float)(top - camera.y());
        float middle = low + .55f * (high - low);
        beamCylinder(buffer, matrix, cx, cz, low, middle, high, radius * 4.5, 24, argb,
                alpha * .07 * pulse, alpha * .04 * pulse);
        beamCylinder(buffer, matrix, cx, cz, low, middle, high, radius * 2.2, 20, argb,
                alpha * .20 * pulse, alpha * .12 * pulse);
        beamCylinder(buffer, matrix, cx, cz, low, middle, high, radius, 16, argb, alpha * .70, alpha * .45);
        beamCylinder(buffer, matrix, cx, cz, low, middle, high, radius * .35, 10, -1, alpha * .50, alpha * .25);

        radialDisc(new Vec3(x, bottom + .02, z), radius * 6, 32, argb, (float)(alpha * .30 * pulse), throughWalls);
    }

    @Override
    public void radialDisc(Vec3 center, double radius, int segments, int argb, float alpha, boolean throughWalls) {
        if (frame == null || radius <= 0 || alpha <= 0 || !visible(
                center.add(-radius, -.01, -radius), center.add(radius, .01, radius))) return;
        var buffer = frame.consumers().getBuffer(throughWalls ? BOX_XRAY : BOX_DEPTH);
        var matrix = frame.matrices().peek();
        float x = (float)(center.x() - camera.x()), y = (float)(center.y() - camera.y());
        float z = (float)(center.z() - camera.z());
        int inner = beamAlpha(argb, alpha), edge = argb & 0xFFFFFF;
        for (int i = 0; i < segments; i++) {
            double a = Math.TAU * i / segments, b = Math.TAU * (i + 1) / segments;
            position(buffer, matrix, x, y, z).color(inner);
            position(buffer, matrix, x + (float)(Math.cos(a) * radius), y,
                    z + (float)(Math.sin(a) * radius)).color(edge);
            position(buffer, matrix, x + (float)(Math.cos(b) * radius), y,
                    z + (float)(Math.sin(b) * radius)).color(edge);
            position(buffer, matrix, x, y, z).color(inner);
        }
    }

    private void beamCylinder(VertexConsumer buffer, MatrixStack.Entry matrix, float x, float z,
                              float low, float middle, float high, double radius, int sides,
                              int argb, double lowAlpha, double middleAlpha) {
        int base = beamAlpha(argb, lowAlpha), mid = beamAlpha(argb, middleAlpha), top = argb & 0xFFFFFF;
        for (int i = 0; i < sides; i++) {
            double a = Math.TAU * i / sides, b = Math.TAU * (i + 1) / sides;
            float ax = x + (float)(Math.cos(a) * radius), az = z + (float)(Math.sin(a) * radius);
            float bx = x + (float)(Math.cos(b) * radius), bz = z + (float)(Math.sin(b) * radius);
            position(buffer, matrix, ax, low, az).color(base);
            position(buffer, matrix, bx, low, bz).color(base);
            position(buffer, matrix, bx, middle, bz).color(mid);
            position(buffer, matrix, ax, middle, az).color(mid);
            position(buffer, matrix, ax, middle, az).color(mid);
            position(buffer, matrix, bx, middle, bz).color(mid);
            position(buffer, matrix, bx, high, bz).color(top);
            position(buffer, matrix, ax, high, az).color(top);
        }
    }

    private static int beamAlpha(int argb, double alpha) {
        return (argb & 0xFFFFFF) | ((int)Math.round((argb >>> 24) * alpha) << 24);
    }

    private boolean visible(Vec3 min, Vec3 max) {
        return frustum == null || frustum.isVisible(new net.minecraft.util.math.Box(
                min.x(), min.y(), min.z(), max.x(), max.y(), max.z()));
    }

    private void face(VertexConsumer b, MatrixStack.Entry m, int c, float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz) {
        position(b, m, ax, ay, az).color(c);
        position(b, m, bx, by, bz).color(c);
        position(b, m, cx, cy, cz).color(c);
        position(b, m, dx, dy, dz).color(c);
    }

    private VertexConsumer position(VertexConsumer buffer, MatrixStack.Entry matrix, float x, float y, float z) {
        matrix.getPositionMatrix().transformPosition(x, y, z, transformed);
        return buffer.vertex(transformed.x, transformed.y, transformed.z);
    }

    @Override
    public void label(Vec3 position, String text, float scale, int color, boolean background) {
        if (frame == null || labels >= 128 || position.distanceSq(camera) > 224 * 224) return;
        drawLabel(frame.matrices(), frame.consumers(), position, camera, text, .025f * Math.clamp(scale, .15f, 5f),
                color, background, TextRenderer.TextLayerType.NORMAL);
        labels++;
    }

    static void drawLabel(MatrixStack matrices, VertexConsumerProvider buffers, Vec3 position, Vec3 camera,
                          String text, float scale, int color, boolean background, TextRenderer.TextLayerType layer) {
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer font = client.textRenderer;
        matrices.push();
        try {
            matrices.translate(position.x() - camera.x(), position.y() - camera.y(), position.z() - camera.z());
            matrices.multiply(client.gameRenderer.getCamera().getRotation());
            matrices.scale(scale, -scale, scale);
            font.draw(text, -font.getWidth(text) / 2f, 0, color, false, matrices.peek().getPositionMatrix(),
                    buffers, layer, background ? 0x66000000 : 0,
                    LightmapTextureManager.MAX_LIGHT_COORDINATE);
        } finally {
            matrices.pop();
        }
    }

    @Override
    public void petal(Vec3 center, float size, float spin, int color, float alpha, float glow) {
        if (frame == null || alpha <= 0f) return;
        var cameraRotation = MinecraftClient.getInstance().gameRenderer.getCamera().getRotation();
        float cos = (float) Math.cos(spin);
        float sin = (float) Math.sin(spin);
        Vector3f right = cameraRotation.transform(new Vector3f(cos, sin, 0));
        Vector3f up = cameraRotation.transform(new Vector3f(-sin, cos, 0));
        if (glow > 0f) petalQuad(center, size * 1.7f, right, up, color, alpha * Math.min(.26f, glow * .11f));
        petalQuad(center, size, right, up, color, alpha);
    }

    private void petalQuad(Vec3 center, float size, Vector3f right, Vector3f up, int color, float alpha) {
        Vec3[] corners = {
                center.add(-right.x * size, -right.y * size, -right.z * size),
                center.add(up.x * size * .48, up.y * size * .48, up.z * size * .48),
                center.add(right.x * size, right.y * size, right.z * size),
                center.add(-up.x * size * .56, -up.y * size * .56, -up.z * size * .56)
        };
        modelQuad(corners, color, alpha, false);
    }

    void clear(String id) {
        particles.removeIf(particle -> id.equals(particle.owner));
        rings.removeIf(ring -> id.equals(ring.owner));
    }

    void clear() {
        particles.clear();
        rings.clear();
        endFrame();
    }
}




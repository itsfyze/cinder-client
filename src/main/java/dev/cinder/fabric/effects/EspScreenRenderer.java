/*
 * Projected bounding-box behavior adapted from Meteor Client ESP (48030717).
 * Copyright (c) Meteor Development. GPL-3.0.
 */
package dev.cinder.fabric.effects;

import dev.cinder.visuals.PlayerEspModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class EspScreenRenderer {
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static ClientWorld world;
    private static Vec3d origin;
    private static Vec3d tracerOrigin;
    private static float delta;
    private static float projectionX;
    private static float projectionY;

    private EspScreenRenderer() {}

    public static void capture(Camera camera, Matrix4f view, Matrix4f projection, float tickDelta) {
        world = MinecraftClient.getInstance().world;
        origin = camera.getCameraPos();
        delta = tickDelta;
        projectionX = projection.m00();
        projectionY = projection.m11();
        VIEW_PROJECTION.set(projection).mul(view);
        var center = new Matrix4f(VIEW_PROJECTION).invert().transform(new Vector4f(0,0,0,1));
        tracerOrigin = Math.abs(center.w) < 1e-8f ? origin : origin.add(center.x/center.w, center.y/center.w, center.z/center.w);
    }

    static boolean projectLabel(ClientWorld currentWorld, Vec3d position, Vector4f clip) {
        if (currentWorld != world || origin == null) return false;
        clip.set((float) (position.x - origin.x), (float) (position.y - origin.y), (float) (position.z - origin.z), 1);
        VIEW_PROJECTION.transform(clip);
        return clip.w > 0 && clip.z >= -clip.w && clip.z <= clip.w;
    }

    public static Vec3d tracerOrigin(ClientWorld current) { return current == world ? tracerOrigin : null; }
    static float projectionX() { return projectionX; }
    static float projectionY() { return projectionY; }

    public static void drawTracers(DrawContext ctx, dev.cinder.visuals.TracersModule tracers) {
        var mc = MinecraftClient.getInstance();
        if (!tracers.enabled() || tracers.style != dev.cinder.visuals.TracersModule.Style.Offscreen
                || mc.options.hudHidden || world != mc.world || origin == null) return;
        float width = ctx.getScaledWindowWidth(), height = ctx.getScaledWindowHeight();
        long now = System.currentTimeMillis();
        float blink = tracers.blinkOffscreen ? tracers.blinkAlpha(now) : 1f;
        float reach = Math.clamp(tracers.distanceOffscreen, 0, 500), size = Math.clamp(tracers.sizeOffscreen, 2, 50);
        var clip = new Vector4f();
        for (var entity : tracers.targets(mc)) {
            var p = entity.getLerpedPos(delta);
            clip.set((float)(p.x - origin.x), (float)(p.y - origin.y), (float)(p.z - origin.z), 1);
            VIEW_PROJECTION.transform(clip);
            if (clip.w > 0 && Math.abs(clip.x) < clip.w && Math.abs(clip.y) < clip.w) continue;
            double angle = Math.atan2(-clip.y * height, clip.x * width);
            int color = tracers.colorOf(mc, entity, now);
            int alpha = (int)((color >>> 24) * blink);
            drawArrow(ctx, width * .5f + reach * (float)Math.cos(angle),
                    height * .5f + reach * (float)Math.sin(angle), size, (float)angle, alpha << 24 | color & 0xFFFFFF);
        }
    }

    private static void drawArrow(DrawContext ctx, float x, float y, float size, float angle, int color) {
        float cos = (float)Math.cos(angle), sin = (float)Math.sin(angle);
        float cx = x - size * 1.26795f / 3f;
        float[] px = {x - size, x + size * .73205f, x - size};
        float[] py = {y - size, y, y + size};
        for (int i = 0; i < 3; i++) {
            float dx = px[i] - cx, dy = py[i] - y;
            px[i] = cx + dx * cos - dy * sin;
            py[i] = y + dx * sin + dy * cos;
        }
        int lo = (int)Math.floor(Math.min(py[0], Math.min(py[1], py[2])));
        int hi = (int)Math.ceil(Math.max(py[0], Math.max(py[1], py[2])));
        for (int row = lo; row <= hi; row++) {
            float left = Float.POSITIVE_INFINITY, right = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < 3; i++) {
                int j = (i + 1) % 3;
                if (py[i] == py[j] || row < Math.min(py[i], py[j]) || row > Math.max(py[i], py[j])) continue;
                float at = px[i] + (px[j] - px[i]) * (row - py[i]) / (py[j] - py[i]);
                left = Math.min(left, at);
                right = Math.max(right, at);
            }
            if (left <= right) ctx.fill((int)Math.floor(left), row, (int)Math.ceil(right), row + 1, color);
        }
    }

    public static void draw(DrawContext ctx, PlayerEspModule esp) {
        var client = MinecraftClient.getInstance();
        var capturedWorld = world;
        world = null;
        if (!esp.enabled() || esp.mode != PlayerEspModule.Mode.TWO_D ||
                capturedWorld == null || capturedWorld != client.world || client.player == null) return;
        int width = ctx.getScaledWindowWidth(), height = ctx.getScaledWindowHeight();
        var corner = new Vector4f();
        double range = Math.clamp(esp.distance, 1, 224);
        for (var player : capturedWorld.getPlayers()) {
            if (player == client.player || player.isRemoved() || (!esp.invisible && player.isInvisible() && !player.isGlowing())) continue;
            var position = player.getLerpedPos(delta);
            if (position.squaredDistanceTo(origin) > range * range) continue;
            if (!esp.throughWalls && !client.player.canSee(player)) continue;
            var box = player.getBoundingBox().offset(position.subtract(new Vec3d(player.getX(), player.getY(), player.getZ()))).offset(origin.negate());
            float left = Float.POSITIVE_INFINITY, top = Float.POSITIVE_INFINITY;
            float right = Float.NEGATIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
            boolean projectable = true;
            for (int i = 0; i < 8; i++) {
                corner.set((float)((i & 1) == 0 ? box.minX : box.maxX),
                    (float)((i & 2) == 0 ? box.minY : box.maxY),
                    (float)((i & 4) == 0 ? box.minZ : box.maxZ), 1);
                VIEW_PROJECTION.transform(corner);
                if (corner.w <= 0 || corner.z < -corner.w) { projectable = false; break; }
                float x = (corner.x / corner.w + 1) * width / 2;
                float y = (1 - corner.y / corner.w) * height / 2;
                left = Math.min(left, x); right = Math.max(right, x);
                top = Math.min(top, y); bottom = Math.max(bottom, y);
            }
            if (!projectable || right <= 0 || bottom <= 0 || left >= width || top >= height) continue;
            int x0 = Math.round(left), y0 = Math.round(top), x1 = Math.round(right), y1 = Math.round(bottom);
            if (x1 <= x0 || y1 <= y0) continue;
            int color = esp.colorFor(player);
            if (esp.shapeMode != PlayerEspModule.ShapeMode.LINES) {
                int alpha = Math.round((color >>> 24) * Math.clamp(esp.fillOpacity, 0, 1));
                ctx.fill(x0, y0, x1, y1, (alpha << 24) | (color & 0xFFFFFF));
            }
            if (esp.shapeMode != PlayerEspModule.ShapeMode.SIDES) {
                ctx.fill(x0, y0, x1, y0 + 1, color);
                ctx.fill(x0, y1 - 1, x1, y1, color);
                ctx.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
                ctx.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
            }
        }
    }
}


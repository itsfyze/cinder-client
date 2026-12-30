package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.Vec3;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.Heightmap;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

public final class WeatherModule extends VisualModule {
    public enum Mode { PETALS }
    public enum Colors { CUSTOM, THEME }
    public Mode mode = Mode.PETALS;
    public Colors colors = Colors.CUSTOM;
    public int density = 1008, radius = 100;
    public float speed = .42f, size = 3.43f, wind = 1.27f, brightness = 1.12f, glow = 2f;
    public float nearFade = 2.29f, surfaceFade = .82f;
    public int customColor = 0xFFD9C4FC;

    private record Petal(Vec3 origin, float phase, long created, int surface) {}
    private final Deque<Petal> petals = new ArrayDeque<>();
    private final Random random = new Random();
    private long lastMs;

    @Override public String id() { return "weather"; }

    @Override
    public void clear() {
        petals.clear();
        lastMs = 0;
    }

    @Override
    public void tick(VisualContext context, VisualRenderer renderer) {
        while (!petals.isEmpty() && context.nowMs() - petals.peekFirst().created() > 5000) petals.removeFirst();
        var world = MinecraftClient.getInstance().world;
        if (world == null || density <= 0 || context.nowMs() - lastMs < 100) return;
        lastMs = context.nowMs();
        int count = Math.clamp(Math.round(density / 125f), 1, 16);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.TAU;
            double reach = Math.pow(random.nextDouble(), 2.65) * Math.clamp(radius, 1, 120);
            var origin = context.camera().add(Math.cos(angle) * reach, random.nextDouble() * 7 - 1, Math.sin(angle) * reach);
            int x = (int) Math.floor(origin.x());
            int z = (int) Math.floor(origin.z());
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            int surface = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
            if (petals.size() >= 256) petals.removeFirst();
            petals.addLast(new Petal(origin, random.nextFloat() * (float) Math.TAU, lastMs, surface));
        }
    }

    @Override
    public void frame(VisualContext context, VisualRenderer renderer) {
        if (size <= 0f || density <= 0) return;
        int tint = colors == Colors.CUSTOM ? customColor : EffectMath.PURPLE;
        double rangeSq = (double) radius * radius;
        for (Petal petal : petals) {
            float time = (context.nowMs() - petal.created()) / 1000f;
            double sway = Math.sin(time * 1.4 + petal.phase());
            var point = petal.origin().add(time * wind * .4 + sway * .22, -time * speed * .85, sway * .38);
            double distanceSq = point.distanceSq(context.camera());
            if (distanceSq > rangeSq || point.y() <= petal.surface()) continue;
            float near = nearFade <= 0f ? 1f : Math.clamp((float) Math.sqrt(distanceSq) / nearFade, 0f, 1f);
            float surface = surfaceFade <= 0f ? 1f : Math.clamp((float) (point.y() - petal.surface()) / surfaceFade, 0f, 1f);
            float fade = Math.clamp(Math.min(time * 4f, (5f - time) * 2f), 0f, 1f);
            renderer.petal(point, Math.min(.46f, size * .052f), time * 1.2f + petal.phase(),
                    tint, Math.clamp(near * surface * fade * brightness, 0f, 1f), glow);
        }
    }
}

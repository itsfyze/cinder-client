package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.Vec3;
import java.util.ArrayDeque;

/** Forge Breadcrumbs converted to bounded 1.21.11 world-rendered lines. */
public final class BreadcrumbsModule extends VisualModule {
    public int maxPoints = 500;
    public float lineWidth = 2f;
    public float fadeTime = 5f;
    public int color = 0xFFFF6400;
    public boolean fade = true;

    private record Sample(Vec3 point, long time) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private long lastSample;

    @Override public String id() { return "breadcrumbs"; }

    @Override public void clear() {
        samples.clear();
        lastSample = 0;
    }

    @Override public void tick(VisualContext context, VisualRenderer renderer) {
        if (context.self() == null || context.nowMs() - lastSample < 50) return;
        var point = context.self().position().add(0, 0.08, 0);
        lastSample = context.nowMs();
        var prev = samples.peekLast();
        if (prev != null && prev.point().distanceSq(point) > 256) samples.clear();
        if (prev == null || prev.point().distanceSq(point) > .015) {
            samples.addLast(new Sample(point, context.nowMs()));
        }
        prune(context.nowMs());
    }

    private void prune(long now) {
        int cap = Math.clamp(maxPoints, 50, 2000);
        long lifetime = (long) (Math.clamp(fadeTime, 1f, 30f) * 1000);
        while (!samples.isEmpty() && (samples.size() > cap ||
                (fade && now - samples.peekFirst().time() > lifetime))) samples.removeFirst();
    }

    @Override public void frame(VisualContext context, VisualRenderer renderer) {
        prune(context.nowMs());
        var previous = (Sample) null;
        long lifetime = (long) (Math.clamp(fadeTime, 1f, 30f) * 1000);
        for (var current : samples) {
            if (previous != null) {
                float alpha = fade ? Math.clamp(1 - (context.nowMs() - current.time()) / (float) lifetime, 0f, 1f) : 1f;
                renderer.line(previous.point(), current.point(), Math.clamp(lineWidth, .5f, 6f) * .02f, color, alpha * .8f);
            }
            previous = current;
        }
    }
}

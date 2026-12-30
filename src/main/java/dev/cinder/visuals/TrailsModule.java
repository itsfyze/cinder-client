package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.Kind;
import dev.cinder.visuals.VisualContext.Vec3;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

public final class TrailsModule extends VisualModule {
    public enum Mode { RIBBONS, DOTS }
    public Mode mode = Mode.RIBBONS;
    public boolean selfOnly = true, landingRipples = true;
    public int durationMs = 992;
    public float size = 1f, intensity = 1f;

    private record Trace(Vec3 pos, long stamp) {}
    private static final class Path {
        final ArrayDeque<Trace> samples = new ArrayDeque<>();
        boolean airborne;
        long seen;
    }
    private final Path local = new Path();
    private final Map<Integer, Path> remote = new HashMap<>();

    @Override public String id() { return "trails"; }

    @Override public void clear() {
        local.samples.clear();
        local.airborne = false;
        remote.clear();
    }

    @Override public void tick(VisualContext c, VisualRenderer r) {
        append(local, c.self().position(), c.self().grounded(), c.nowMs(), r);
        remote.values().removeIf(path -> c.nowMs() - path.seen > Math.max(durationMs, 100));
        if (selfOnly) {
            remote.clear();
            return;
        }
        for (var entity : c.entities()) {
            if (entity.kind() != Kind.PLAYER || entity.position().distanceSq(c.camera()) > 64 * 64) continue;
            Path path = remote.get(entity.id());
            if (path == null) {
                if (remote.size() >= 24) continue;
                path = new Path();
                remote.put(entity.id(), path);
            }
            append(path, entity.position(), entity.grounded(), c.nowMs(), r);
        }
    }

    private void append(Path path, Vec3 pos, boolean grounded, long now, VisualRenderer renderer) {
        if (path.airborne && grounded && landingRipples) {
            renderer.ring(pos.add(0, .025, 0), Math.max(.2f, size), .025f, EffectMath.CYAN, clamp(intensity, 0, 1));
        }
        path.airborne = !grounded;
        path.seen = now;
        var previous = path.samples.peekLast();
        if (previous == null || previous.pos().distanceSq(pos) > .018) {
            if (previous != null && previous.pos().distanceSq(pos) > 256) path.samples.clear();
            if (path.samples.size() >= 128) path.samples.removeFirst();
            path.samples.addLast(new Trace(pos, now));
        }
        while (!path.samples.isEmpty() && now - path.samples.peekFirst().stamp() > Math.max(durationMs, 100)) {
            path.samples.removeFirst();
        }
    }

    @Override public void frame(VisualContext c, VisualRenderer r) {
        draw(local, c.nowMs(), r);
        if (!selfOnly) for (Path path : remote.values()) draw(path, c.nowMs(), r);
    }

    private void draw(Path path, long now, VisualRenderer renderer) {
        Trace previous = null;
        for (Trace trace : path.samples) {
            float fade = clamp(1 - (now - trace.stamp()) / (float) Math.max(durationMs, 100), 0, 1) * intensity;
            if (mode == Mode.RIBBONS && previous != null) {
                renderer.line(previous.pos().add(0, .15, 0), trace.pos().add(0, .15, 0),
                        Math.max(.01f, .06f * size), EffectMath.PURPLE, fade);
            } else if (mode == Mode.DOTS) {
                Vec3 center = trace.pos().add(0, .08, 0);
                renderer.line(center.add(-.025 * size, 0, 0), center.add(.025 * size, 0, 0),
                        Math.max(.01f, .04f * size), EffectMath.CYAN, fade);
            }
            previous = trace;
        }
    }
}


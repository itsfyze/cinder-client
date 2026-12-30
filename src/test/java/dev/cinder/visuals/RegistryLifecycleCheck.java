package dev.cinder.visuals;

import java.util.List;
import java.util.Map;

public final class RegistryLifecycleCheck {
    static final class Probe extends VisualModule {
        int ticks, frames, events, clears, disables;
        public String id() { return "probe"; }
        public void tick(VisualContext c, VisualRenderer r) { ticks++; }
        public void frame(VisualContext c, VisualRenderer r) { frames++; }
        public void event(VisualEvent e, VisualContext c, VisualRenderer r) { events++; }
        public void clear() { clears++; }
    }

    public static void run() {
        int[] calls = {0, 0};
        var broken = new VisualModule() {
            public String id() { return "failed_enable"; }
            protected void onEnabled() { throw new IllegalStateException("start"); }
            public void clear() { calls[0]++; throw new IllegalStateException("clear"); }
        };
        broken.setDisableListener(() -> calls[1]++);
        try {
            broken.setEnabled(true);
            throw new AssertionError("failed enable returned successfully");
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().equals("start") || expected.getSuppressed().length != 1)
                throw new AssertionError("cleanup masked initialization failure", expected);
        }
        if (broken.enabled() || calls[0] != 1 || calls[1] != 1) throw new AssertionError("failed enable leaked state");
        var registry = new VisualRegistry();
        var probe = new Probe();
        probe.setDisableListener(() -> probe.disables++);
        registry.register(probe);
        var origin = new VisualContext.Vec3(0, 0, 0);
        var player = new VisualContext.PlayerState(origin, origin, true, 0, 0, 0, 0);
        var context = new VisualContext(1, 0, origin, player, List.of());
        VisualRenderer renderer = new VisualRenderer() {
            public void particle(VisualContext.Vec3 p, VisualContext.Vec3 v, int c, float s, int l) {}
            public void ring(VisualContext.Vec3 p, float r, float t, int c, float a) {}
            public void line(VisualContext.Vec3 a, VisualContext.Vec3 b, float w, int c, float alpha) {}
            public void label(VisualContext.Vec3 p, String s, float scale, int color, boolean bg) {}
        };
        var event = new VisualEvent(VisualEvent.Type.HIT, origin, origin, 0, 1);
        registry.tick(context, renderer); registry.frame(context, renderer); registry.event(event, context, renderer);
        if (probe.ticks != 0 || probe.frames != 0 || probe.events != 0) throw new AssertionError("disabled dispatch");
        probe.setEnabled(true);
        registry.tick(context, renderer); registry.frame(context, renderer); registry.event(event, context, renderer);
        if (probe.ticks != 1 || probe.frames != 1 || probe.events != 1) throw new AssertionError("enabled dispatch");
        registry.reset();
        if (probe.clears != 1 || !probe.enabled()) throw new AssertionError("world reset");
        probe.setEnabled(false); probe.setEnabled(false);
        if (probe.clears != 2 || probe.disables != 1) throw new AssertionError("disable cleanup");
        System.out.println("Registry enabled dispatch, world reset and disable cleanup passed");
    }
}

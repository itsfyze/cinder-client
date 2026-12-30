package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

public final class KillEffectModule extends VisualModule {
    public enum Scope { COMBAT, ALL }
    public Scope scope = Scope.COMBAT;
    public float duration = 3f, size = 1.25f;
    public int particles = 36;
    public boolean soul = true, shockwave = true;

    private record Soul(Vec3 origin, long created) {}
    private final Deque<Soul> souls = new ArrayDeque<>();

    @Override public String id() { return "kill_effect"; }
    @Override public void clear() { souls.clear(); }

    @Override
    public void event(VisualEvent event, VisualContext context, VisualRenderer renderer) {
        if (event.type() != VisualEvent.Type.KILL || event.position() == null) return;
        EffectMath.burst(renderer, event.position(), particles, .4f * size, (int) (duration * 1000),
                EffectMath.PURPLE, event.timestampMs() + event.entityId(), .18);
        if (shockwave) renderer.ring(event.position(), size, .08f, EffectMath.CYAN, .95f);
        if (soul) {
            if (souls.size() >= 12) souls.removeFirst();
            souls.addLast(new Soul(event.position(), context.nowMs()));
        }
    }

    @Override
    public void frame(VisualContext context, VisualRenderer renderer) {
        long life = Math.max(100, (long) (duration * 1000));
        while (!souls.isEmpty() && context.nowMs() - souls.peekFirst().created() >= life) souls.removeFirst();
        if (!soul) {
            souls.clear();
            return;
        }
        for (Soul ghost : souls) {
            float time = Math.clamp((context.nowMs() - ghost.created()) / (float) life, 0f, 1f);
            var center = ghost.origin().add(0, size * (.32 + time * 1.45), 0);
            renderer.petal(center.add(0, size * .15, 0), size * .18f, 0, EffectMath.PURPLE, (1 - time) * .72f, 1.4f);
            renderer.petal(center.add(0, -size * .10, 0), size * .31f, (float) (Math.PI / 2),
                    EffectMath.CYAN, (1 - time) * .57f, 1f);
        }
    }
}

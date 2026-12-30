package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.Kind;
import dev.cinder.visuals.VisualContext.Vec3;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

public final class JumpCirclesModule extends VisualModule {
    public boolean selfOnly = false;
    public float maxRadius = 1f, thickness = .04f, glowDistance = .5f;
    public int durationMs = 1701;
    private final Deque<Ring> rings = new ArrayDeque<>();
    private final Set<Integer> remoteAirborne = new HashSet<>();
    private boolean wasAirborne;
    private record Ring(Vec3 pos, long created, boolean local) {}

    @Override public String id() { return "jump_circles"; }

    @Override public void clear() {
        rings.clear();
        remoteAirborne.clear();
        wasAirborne = false;
    }

    @Override
    public void tick(VisualContext c, VisualRenderer r) {
        boolean airborne = !c.self().grounded();
        if (wasAirborne && !airborne) land(c.self().position(), c.nowMs(), true);
        wasAirborne = airborne;

        Set<Integer> observed = new HashSet<>();
        if (!selfOnly) {
            for (var entity : c.entities()) {
                if (entity.kind() != Kind.PLAYER) continue;
                observed.add(entity.id());
                if (!entity.grounded()) remoteAirborne.add(entity.id());
                else if (remoteAirborne.remove(entity.id())) land(entity.position(), c.nowMs(), false);
            }
        }
        remoteAirborne.retainAll(observed);
        while (!rings.isEmpty() && c.nowMs() - rings.peekFirst().created() >= Math.max(100, durationMs)) {
            rings.removeFirst();
        }
    }

    private void land(Vec3 point, long now, boolean local) {
        if (rings.size() >= 12) rings.removeFirst();
        rings.addLast(new Ring(point.add(0, .04, 0), now, local));
    }

    @Override
    public void frame(VisualContext c, VisualRenderer r) {
        for (Ring ring : rings) {
            if (selfOnly && !ring.local()) continue;
            float time = clamp((c.nowMs() - ring.created()) / (float) Math.max(durationMs, 100), 0, 1);
            float radius = Math.max(.05f, maxRadius * time);
            if (glowDistance > 0) {
                EffectMath.circle(r, ring.pos(), radius, 48,
                        thickness + Math.min(.15f, glowDistance * .06f), EffectMath.CYAN, .25f * (1 - time));
            }
            EffectMath.circle(r, ring.pos(), radius, 48, thickness, EffectMath.CYAN, 1 - time);
        }
    }
}


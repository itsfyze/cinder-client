package dev.cinder.visuals;

import java.util.ArrayDeque;
import dev.cinder.visuals.VisualContext.Vec3;

public final class ShieldEffectsModule extends VisualModule {
    public boolean self = true, otherPlayers = true, blockingSurface = true,
            blockImpacts = true, breakEffects = true, particles = true;
    public float intensity = 1f, duration = .9f, distance = 48f;

    private record Impact(int entity, Vec3 point, long started, int lifetime, boolean broken) {}
    private final ArrayDeque<Impact> impacts = new ArrayDeque<>();

    @Override public String id() { return "shield_effects"; }

    @Override public void clear() { impacts.clear(); }

    @Override
    public void event(VisualEvent event, VisualContext context, VisualRenderer renderer) {
        if (event.position() == null || event.position().distanceSq(context.camera()) > distance * distance ||
                intensity <= 0 || duration <= 0) return;
        boolean broken = event.type() == VisualEvent.Type.SHIELD_BREAK;
        if (broken ? !breakEffects : event.type() != VisualEvent.Type.SHIELD_BLOCK || !blockImpacts) return;

        int lifetime = Math.max(1, Math.round(duration * 1000));
        for (var impact : impacts) {
            if (impact.entity() == event.entityId() && impact.broken() == broken &&
                    context.nowMs() - impact.started() < 65) return;
        }
        if (impacts.size() >= 32) impacts.removeFirst();
        impacts.addLast(new Impact(event.entityId(), event.position(), context.nowMs(), lifetime, broken));
        if (particles) {
            EffectMath.burst(renderer, event.position(), broken ? 18 : 9, broken ? .55f : .35f, lifetime,
                    broken ? EffectMath.PURPLE : EffectMath.CYAN, event.timestampMs(),
                    (broken ? .18 : .08) * intensity);
        }
    }

    @Override
    public void frame(VisualContext context, VisualRenderer renderer) {
        impacts.removeIf(impact -> context.nowMs() - impact.started() >= impact.lifetime());
        for (var impact : impacts) {
            if (impact.point().distanceSq(context.camera()) > distance * distance ||
                    (impact.broken() ? !breakEffects : !blockImpacts)) continue;
            float progress = (context.nowMs() - impact.started()) / (float) impact.lifetime();
            float size = impact.broken() ? .65f : .45f;
            renderer.ring(impact.point(), size * (.75f + progress * .5f), .04f,
                    impact.broken() ? EffectMath.PURPLE : EffectMath.CYAN,
                    Math.clamp(intensity, 0, 1) * (1 - progress));
        }
    }
}

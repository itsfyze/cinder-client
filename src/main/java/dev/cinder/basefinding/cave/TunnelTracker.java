package dev.cinder.basefinding.cave;

import java.util.ArrayList;
import java.util.List;

/**
 * Tracks drill tunnels between scan passes, reconstructed from the original tracker usage:
 * segments detected again near a known tunnel refresh it instead of duplicating, newly found
 * tunnels are reported once for the chat message, and tunnels beyond the reach expire.
 */
public final class TunnelTracker {
    /** A tracked tunnel segment with animation state. */
    public static final class Tracked {
        public TunnelLayerFinder.Segment segment;
        public float fade;

        Tracked(TunnelLayerFinder.Segment segment) {
            this.segment = segment;
        }

        public float centerX() {
            return (segment.x1() + segment.x2()) / 2.0F;
        }

        public float centerZ() {
            return (segment.z1() + segment.z2()) / 2.0F;
        }

        public float length() {
            float dx = segment.x2() - segment.x1();
            float dz = segment.z2() - segment.z1();
            return (float) Math.sqrt(dx * dx + dz * dz);
        }
    }

    private final List<Tracked> tracked = new ArrayList<>();
    private List<Tracked> discovered = new ArrayList<>();

    public List<Tracked> tracked() {
        return tracked;
    }

    public void clear() {
        tracked.clear();
        discovered.clear();
    }

    /** Tunnels found in the latest merge, for the chat message. */
    public List<Tracked> takeDiscovered() {
        if (discovered.isEmpty()) return List.of();
        List<Tracked> found = discovered;
        discovered = new ArrayList<>();
        return found;
    }

    /** Merges fresh segments; reports genuinely new tunnels. */
    public void update(List<TunnelLayerFinder.Segment> segments, double px, double pz, double maxDistance) {
        discovered.clear();
        List<Tracked> next = new ArrayList<>(segments.size());
        for (TunnelLayerFinder.Segment segment : segments) {
            float mx = (segment.x1() + segment.x2()) / 2.0F;
            float mz = (segment.z1() + segment.z2()) / 2.0F;
            if ((mx - px) * (mx - px) + (mz - pz) * (mz - pz) > maxDistance * maxDistance) continue;
            Tracked existing = takeMatching(mx, segment.y(), mz);
            boolean isNew = existing == null;
            if (isNew) existing = new Tracked(segment);
            else existing.segment = segment;
            next.add(existing);
            if (isNew) discovered.add(existing);
        }
        tracked.clear();
        tracked.addAll(next);
    }

    private Tracked takeMatching(float mx, int y, float mz) {
        int nearest = -1;
        float best = 4 * 4;
        for (int i = 0; i < tracked.size(); i++) {
            Tracked candidate = tracked.get(i);
            float dx = candidate.centerX() - mx;
            float dy = candidate.segment.y() - y;
            float dz = candidate.centerZ() - mz;
            float d = dx * dx + dy * dy + dz * dz;
            if (d < best || (d == best && nearest == -1)) {
                best = d;
                nearest = i;
                if (d == 0) break;
            }
        }
        return nearest < 0 ? null : tracked.remove(nearest);
    }

    public void animate(float delta, boolean active) {
        float speed = (float) (1.0 - Math.exp(-delta * 12.0));
        for (Tracked entry : tracked) {
            float target = active ? 1.0F : 0.0F;
            entry.fade += (target - entry.fade) * speed;
        }
    }

    /** Expires tunnels beyond the reach and caps the tracked set. */
    public void expire(double px, double pz, double maxDistance, int limit) {
        tracked.removeIf(entry -> {
            float dx = entry.centerX() - (float) px;
            float dz = entry.centerZ() - (float) pz;
            return dx * dx + dz * dz > maxDistance * maxDistance;
        });
        while (tracked.size() > limit) {
            double worst = -1;
            int worstIndex = -1;
            for (int i = 0; i < tracked.size(); i++) {
                Tracked entry = tracked.get(i);
                float dx = entry.centerX() - (float) px;
                float dz = entry.centerZ() - (float) pz;
                double d = dx * dx + dz * dz;
                if (d > worst) {
                    worst = d;
                    worstIndex = i;
                }
            }
            if (worstIndex < 0) break;
            tracked.remove(worstIndex);
        }
    }
}

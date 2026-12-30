package dev.cinder.basefinding.cave;

import java.util.ArrayList;
import java.util.List;

/**
 * Tracks caves between scan passes, reconstructed from the original tracker usage: markers
 * keep their animation state while the same cave is re-detected (matched by position), the
 * closest cave at or above the accent rating gets the accent colour, only the nearest
 * {@code most} caves above the {@code smallest} rating are shown, and stale caves expire
 * once beyond the combined beam/label reach.
 */
public final class CaveTracker {
    /** A tracked cave with its animation state. */
    public static final class Tracked {
        public CaveScanner.Cave cave;
        public float fade;
        public float highlight;
        public float focus;
        public float lift;

        Tracked(CaveScanner.Cave cave) {
            this.cave = cave;
        }
    }

    private final List<Tracked> tracked = new ArrayList<>();
    private Tracked closest;

    public List<Tracked> tracked() {
        return tracked;
    }

    public Tracked closest() {
        return closest;
    }

    public boolean isClosest(Tracked candidate) {
        return candidate == closest;
    }

    public void clear() {
        tracked.clear();
        closest = null;
    }

    /** Retain animation state only. The latest scan owns the position and rating. */
    public void update(CaveScanner.Result result, double px, double py, double pz, double maxDistance,
                       int closestFrom) {
        List<Tracked> next = new ArrayList<>(result.caves().size());
        closest = null;
        double best = Double.POSITIVE_INFINITY;
        for (CaveScanner.Cave cave : result.caves()) {
            double d = distanceSquared(cave, px, py, pz);
            if (d > maxDistance * maxDistance) continue;
            Tracked entry = takeMatching(cave);
            if (entry == null) entry = new Tracked(cave);
            else entry.cave = cave;
            next.add(entry);
            if (cave.rating >= closestFrom && d < best) {
                best = d;
                closest = entry;
            }
        }
        tracked.clear();
        tracked.addAll(next);
    }

    private Tracked takeMatching(CaveScanner.Cave cave) {
        int nearest = -1;
        double best = 24 * 24;
        for (int i = 0; i < tracked.size(); i++) {
            double d = distanceSquared(tracked.get(i).cave, cave.x, cave.y, cave.z);
            if (d < best || (d == best && nearest == -1)) {
                best = d;
                nearest = i;
                if (d == 0) break;
            }
        }
        return nearest < 0 ? null : tracked.remove(nearest);
    }

    /** Steps the fade/highlight animations; active fades caves in, inactive out. */
    public void animate(float delta, boolean active) {
        float speed = (float) (1.0 - Math.exp(-delta * 12.0));
        for (Tracked entry : tracked) {
            float target = active ? 1.0F : 0.0F;
            entry.fade += (target - entry.fade) * speed;
            float highlightTarget = entry == closest && active ? 1.0F : 0.0F;
            entry.highlight += (highlightTarget - entry.highlight) * speed;
        }
    }

    /** Limits the visible set to the nearest {@code most} caves with rating >= smallest. */
    public List<Tracked> visible(double px, double py, double pz, int smallest, int closestFrom, int most) {
        int limit = Math.min(most, tracked.size());
        closest = null;
        if (limit <= 0) return List.of();
        List<Tracked> visible = new ArrayList<>(limit);
        double[] distances = new double[limit];
        for (Tracked entry : tracked) {
            if (entry.cave.rating < smallest) continue;
            double d = distanceSquared(entry.cave, px, py, pz);
            int count = visible.size();
            if (count == limit && d >= distances[limit - 1]) continue;
            int index = count;
            while (index > 0 && d < distances[index - 1]) index--;
            if (count == limit) {
                visible.removeLast();
                count--;
            }
            System.arraycopy(distances, index, distances, index + 1, count - index);
            distances[index] = d;
            visible.add(index, entry);
        }
        for (Tracked entry : visible) {
            if (entry.cave.rating >= closestFrom) {
                closest = entry;
                break;
            }
        }
        return visible;
    }

    private static double distanceSquared(CaveScanner.Cave cave, double px, double py, double pz) {
        double dx = cave.x - px;
        double dy = cave.y - py;
        double dz = cave.z - pz;
        return dx * dx + dy * dy + dz * dz;
    }
}

package dev.cinder.visuals;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Collects temporary, client-side sneak requests without modifying the physical Shift binding.
 * The KeyboardInput Mixin ORs these requests with the real key for each movement snapshot.
 */
public final class SneakInputCoordinator {
    private static final Set<Object> OWNERS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static Object physicalOverride;

    private SneakInputCoordinator() {}

    public static void setRequested(Object owner, boolean requested) {
        if (requested) OWNERS.add(owner);
        else OWNERS.remove(owner);
    }

    public static void release(Object owner) {
        OWNERS.remove(owner);
        if (physicalOverride == owner) physicalOverride = null;
    }

    public static void reset() {
        OWNERS.clear();
        physicalOverride = null;
    }

    public static void setPhysicalOverride(Object owner, boolean enabled) {
        if (enabled) physicalOverride = owner;
        else if (physicalOverride == owner) physicalOverride = null;
    }

    public static boolean effective(boolean physical) {
        return requested() || (physical && physicalOverride == null);
    }

    public static boolean requestedBy(Object owner) { return OWNERS.contains(owner); }

    public static boolean requested() {
        return !OWNERS.isEmpty();
    }
}

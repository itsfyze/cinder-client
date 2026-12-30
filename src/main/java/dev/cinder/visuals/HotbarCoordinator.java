package dev.cinder.visuals;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Coordinates temporary hotbar selection on the client thread. */
final class HotbarCoordinator {
    private static final Set<Object> requests = Collections.newSetFromMap(new IdentityHashMap<>());
    private static Object owner;
    private static Runnable releaseOwner;
    private static BooleanSupplier manuallyChanged;
    private static boolean manualSuppression;

    private HotbarCoordinator() {}

    static boolean acquire(Object next, Runnable release, BooleanSupplier manualChange) {
        requests.add(next);
        if (manualSuppression) return false;
        if (owner == next) return true;
        if (owner != null) {
            boolean changed = manuallyChanged.getAsBoolean();
            releaseOwner.run();
            if (changed) {
                manualSuppression = true;
                return false;
            }
        }
        owner = next;
        releaseOwner = release;
        manuallyChanged = manualChange;
        return true;
    }

    static void release(Object current) {
        requests.remove(current);
        if (owner == current) {
            owner = null;
            releaseOwner = null;
            manuallyChanged = null;
        }
        if (requests.isEmpty()) manualSuppression = false;
    }
}

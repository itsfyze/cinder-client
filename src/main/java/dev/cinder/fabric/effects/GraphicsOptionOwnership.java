package dev.cinder.fabric.effects;

import java.util.*;
import net.minecraft.client.option.SimpleOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tracks temporary option writes on the client thread. External setter attempts release ownership. */
public final class GraphicsOptionOwnership {
    private static final Logger LOG = dev.cinder.fabric.CinderLog.logger();
    private final String owner;
    private final Map<SimpleOption<?>, Lease<?>> leases = new IdentityHashMap<>();
    private final Set<SimpleOption<?>> reported = Collections.newSetFromMap(new IdentityHashMap<>());
    private final ThreadLocal<SimpleOption<?>> writing = new ThreadLocal<>();
    private record Lease<T>(SimpleOption<T> option, T previous, T forced) {}

    public GraphicsOptionOwnership(String owner) { this.owner = owner; }

    public synchronized void optionWritten(SimpleOption<?> option) {
        if (writing.get() != option) { leases.remove(option); reported.remove(option); }
    }

    @SuppressWarnings("unchecked")
    public synchronized <T> void force(SimpleOption<T> option, T value) {
        T before = option.getValue();
        Lease<T> old = (Lease<T>) leases.get(option);
        if (old != null && !Objects.equals(before, old.forced())) {
            leases.remove(option); old = null;
        }
        if (Objects.equals(before, value)) return;
        T original = old == null ? before : old.previous();
        Lease<T> proposed = new Lease<>(option, original, value);
        leases.put(option, proposed);
        writing.set(option);
        try { option.setValue(value); }
        finally {
            writing.remove();
            if (!Objects.equals(option.getValue(), value)) {
                if (old != null && Objects.equals(option.getValue(), old.forced())) leases.put(option, old);
                else leases.remove(option);
            } else reported.remove(option);
        }
    }

    /** Restore independently. A failed write that leaves the forced value in place remains retryable. */
    public synchronized boolean restore() {
        for (Lease<?> lease : List.copyOf(leases.values())) restoreOne(lease);
        return leases.isEmpty();
    }

    private <T> void restoreOne(Lease<T> lease) {
        var option = lease.option();
        if (leases.get(option) != lease) return;
        try {
            if (!Objects.equals(option.getValue(), lease.forced())) {
                leases.remove(option); reported.remove(option); return;
            }
            writing.set(option);
            option.setValue(lease.previous());
            if (Objects.equals(option.getValue(), lease.forced())) {
                if (reported.add(option)) LOG.warn("{} option restoration was rejected; retaining ownership for retry", owner);
            } else { leases.remove(option); reported.remove(option); }
        } catch (RuntimeException failure) {
            if (reported.add(option)) LOG.warn("{} option restoration failed; other options will still be restored", owner, failure);
            // A callback may have thrown after the value was already restored.
            if (!Objects.equals(option.getValue(), lease.forced())) {
                leases.remove(option); reported.remove(option);
            }
        } finally { writing.remove(); }
    }
}

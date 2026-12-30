package dev.cinder.basefinding.parity.util;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Compatibility facade for the identical native session worker. */
public final class SessionWorker<T> implements AutoCloseable {
   private final dev.cinder.basefinding.SessionWorker<T> delegate;
   public SessionWorker(String name) { delegate = new dev.cinder.basefinding.SessionWorker<>(name); }
   public boolean busy() { return delegate.busy(); }
   public void submit(Callable<T> task) { delegate.submit(task); }
   public void poll(Consumer<T> apply) { delegate.poll(apply); }
   @Override public void close() { delegate.close(); }
}
